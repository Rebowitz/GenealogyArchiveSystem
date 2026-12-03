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

## sd-20261201-03 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46797799951` (Gate B feasibility (guarded)), commit `ccb0511aea4db4affc1bedecfdf1ea5df6a7eada`, created 2026-12-02T02:48:14Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261201-03 invoked by head commit ccb0511aea4db4affc1bedecfdf1ea5df6a7eada
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/4):

```
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 1180 full; 7836 full; 9408 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/4):

```
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (j) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (k) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (o) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (q) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKey7199c82b0d234e4e96b54b44cb39fa4d\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKey7199c82b0d234e4e96b54b44cb39fa4d\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_774b1b3f94, history installed_by gateb_adm_774b1b3f94, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/4):

```
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held concurrently, acquired within 26563 ms); OS view: java.exe           pid: 62392  type: File           488: C:\gateb-fence-f140e82f\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | parent exit or child liveness not confirmed
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-f140e82f\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-f140e82f\filelink-12\fence, C:\gateb-work-f140e82f\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [28008] terminated by the admin role; W2: process lockHeld=true refusal=01a234de-b2a0-73ef-9675-4b6cce66ba91:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234de-d449-7e51-bf44-3562e40c9970:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234de-dded-7de9-839e-7a098cca51a9:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234de-dded-7de9-839e-7a098cca51a9:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/4):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234e1-117e-79a9-ba10-30ca5c0597e0, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-INVALID | [Web observes Worker: dead -> ABSENT (no_process_with_pid_7980); live -> ABSENT (no_process_with_pid_7980), Worker observes Web: dead -> ABSENT (no_process_with_pid_8216); live -> ABSENT (no_process_with_pid_8216), administrator observes Worker: dead -> ABSENT (no_process_with_pid_10104); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_7580); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T03:12:38.626Z -> canonical 2026-12-02T03:12:38.626Z -> timestamptz 2026-12-02T03:12:38.626Z exact; OS source Win32_Process.CreationDate raw 134406547586268160 (derived 2026-12-02T03:12:38.626816Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 8988 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=62392, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=47336, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/4):

```
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 8796 full; 4492 full; 1948 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/4):

```
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (j) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (k) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (o) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (q) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKeyae4cec04faff4a2e80a4b9e2615dc186\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKeyae4cec04faff4a2e80a4b9e2615dc186\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_1fca6798bd, history installed_by gateb_adm_1fca6798bd, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/4):

```
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held concurrently, acquired within 24608 ms); OS view: java.exe           pid: 35412  type: File           484: C:\gateb-fence-381196c6\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | parent exit or child liveness not confirmed
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-381196c6\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-381196c6\filelink-12\fence, C:\gateb-work-381196c6\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [26200] terminated by the admin role; W2: process lockHeld=true refusal=01a234db-51b7-7434-9b37-0b311fbd513a:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234db-6b6c-7358-b269-c59c4da85f5f:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234db-7286-7045-ba98-e1aa605b6e7c:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234db-7286-7045-ba98-e1aa605b6e7c:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/4):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234dd-97c0-7db4-8ea7-9b58cc57bd4f, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-INVALID | [Web observes Worker: dead -> ABSENT (no_process_with_pid_4008); live -> ABSENT (no_process_with_pid_4008), Worker observes Web: dead -> ABSENT (no_process_with_pid_7348); live -> ABSENT (no_process_with_pid_7348), administrator observes Worker: dead -> ABSENT (no_process_with_pid_4432); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_9680); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T03:10:02.914Z -> canonical 2026-12-02T03:10:02.914Z -> timestamptz 2026-12-02T03:10:02.914Z exact; OS source Win32_Process.CreationDate raw 134406546029143960 (derived 2026-12-02T03:10:02.914396Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 10424 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=35412, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=18484, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/3):

```
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh11343488593732538664/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh11343488593732538664/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh11343488593732538664/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh11343488593732538664/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh11343488593732538664/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh11343488593732538664/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh11343488593732538664/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh11343488593732538664/dangli [truncated; full text in the artifact]
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_4203); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_4263); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_4323); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T02:50:54.300Z -> canonical 2026-12-02T02:50:54.300Z -> timestamptz 2026-12-02T02:50:54.300Z exact; OS source /proc/4381/stat field 22 raw 14830 (derived 2026-12-02T02:50:54.300Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T02:50:54.430Z, t+1: SAME start=2026-12-02T02:50:54.430Z, t+2: SAME start=2026-12-02T02:50:54.430Z, after +90 s step: DIFFERENT start=2026-12-02T02:52:24.430Z, after stepping back: SAME, t+3: SAME start=2026-12-02T02:50:54.430Z, t+4: SAME start=2026-12-02T02:50:54.430Z, t+5: SAME start=2026-12-02T02:50:54.430Z, t+6: SAME start=2026-12-02T02:50:54.430Z, t+7: SAME start=2026-12-02T02:50:54.430Z, t+8: SAME start=2026-12-02T02:50:54.430Z, t+9: SAME start=2026-12-02T02:50:54.430Z, t+10: SAME start=2026-12-02T02:50:54.430Z, t+11: SAME start=2026-12-02T02:50:54.430Z, t+12: SAME start=2026-12-02T02:50:54.430Z, t+13: SAME start=2026-12-02T02:50:54.430Z, t+14: SAME start=2026-12-02T02:50:54.430Z, t+15: SA [truncated; full text in the artifact]
P1 | 6 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/3):

```
Proof 2 | (o) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (q) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=5126, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=5146, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=5166, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held concurrently, acquired within 310 ms); OS view: inode 4011854: 2: POSIX  ADVISORY  READ 5146 fc:00:4011854 0 EOF | 9: POSIX  ADVISORY  READ 5126 fc:00:4011854 0 EOF | 18: POSIX  ADVISORY  READ 5166 fc:00:4011854 0 EOF | 
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS
P2 | 4 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 5 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 7 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 8 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 9 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:ffe3f1daf4b39299, genealogy-archive=VALID /etc/machine-id sha256:ffe3f1daf4b39299, root=VALID /etc/machine-id sha256:ffe3f1daf4b39299}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:ffe3f1daf4b39299
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/3):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234bf-e9cd-77e8-ac8b-2141eb2f1359, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_63d9da2794, history installed_by gateb_adm_63d9da2794, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 4187 full; 4188 full; 4190 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5580] terminated by the admin role; W2: process lockHeld=true refusal=01a234bd-dd24-712b-914b-02ed9ce65a7c:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234bd-e975-73b8-a4c4-07f1ee9f1d96:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234bd-ecfa-7131-a90d-d1b7e83a35ff:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234bd-ecfa-7131-a90d-d1b7e83a35ff:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (j) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (k) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/3):

```
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS
P2 | 4 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 5 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 7 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 8 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 9 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:00e3730e407e8ed7, genealogy-archive=VALID /etc/machine-id sha256:00e3730e407e8ed7, root=VALID /etc/machine-id sha256:00e3730e407e8ed7}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:00e3730e407e8ed7
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh4946904486329098969/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh4946904486329098969/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh4946904486329098969/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh4946904486329098969/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh4946904486329098969/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh4946904486329098969/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh4946904486329098969/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh4946904486329098969/dangling, reas [truncated; full text in the artifact]
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234bf-c438-7ffc-b89a-96975197b5c7, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/3):

```
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_5288); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_5349); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_5408); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T02:50:33.270Z -> canonical 2026-12-02T02:50:33.270Z -> timestamptz 2026-12-02T02:50:33.270Z exact; OS source /proc/5466/stat field 22 raw 9127 (derived 2026-12-02T02:50:33.270Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T02:50:33.400Z, t+1: SAME start=2026-12-02T02:50:33.400Z, t+2: SAME start=2026-12-02T02:50:33.400Z, after +90 s step: DIFFERENT start=2026-12-02T02:52:03.400Z, after stepping back: SAME, t+3: SAME start=2026-12-02T02:50:33.400Z, t+4: SAME start=2026-12-02T02:50:33.400Z, t+5: SAME start=2026-12-02T02:50:33.400Z, t+6: SAME start=2026-12-02T02:50:33.400Z, t+7: SAME start=2026-12-02T02:50:33.400Z, t+8: SAME start=2026-12-02T02:50:33.400Z, t+9: SAME start=2026-12-02T02:50:33.400Z, t+10: SAME start=2026-12-02T02:50:33.400Z, t+11: SAME start=2026-12-02T02:50:33.400Z, t+12: SAME start=2026-12-02T02:50:33.400Z, t+13: SAME start=2026-12-02T02:50:33.400Z, t+14: SAME start=2026-12-02T02:50:33.400Z, t+15: SA [truncated; full text in the artifact]
P1 | 6 | OBSERVED-INVALID | harness defect: the runner ended without recording this case
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=6238, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=6258, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=6278, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held concurrently, acquired within 311 ms); OS view: inode 4734576: 5: POSIX  ADVISORY  READ 6278 08:01:4734576 0 EOF | 6: POSIX  ADVISORY  READ 6258 08:01:4734576 0 EOF | 8: POSIX  ADVISORY  READ 6238 08:01:4734576 0 EOF | 
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/3):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [6761] terminated by the admin role; W2: process lockHeld=true refusal=01a234bd-aabe-76d7-8923-8fbe3f15acec:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234bd-bb76-7f0d-8912-3404f3125dc3:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234bd-c065-7c17-962f-90dec4a06edf:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234bd-c065-7c17-962f-90dec4a06edf:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (j) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (k) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (o) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (q) | OBSERVED-INVALID | harness defect: the runner ended without recording this case
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_17bf8d8ca9, history installed_by gateb_adm_17bf8d8ca9, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 5272 full; 5273 full; 5275 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```

**Builder's classification (sd-20261201-03).**
- Corrections from sd-01 confirmed on all four cells: V-R 4 now sees every backend's details (pg_read_all_stats);
  V-R N same-role signalling recorded as present; F-T ran (all three cases observed PASS).
- **P1 point 5, Linux (L16, L18): substantive observation.** After a +90 s wall-clock step a fresh JVM derived the
  live subject's start instant 90 s later and classified it DIFFERENT; after stepping back, SAME. GAS-GB-PREP-009
  item 6. Not corrected (plan §8.6).
- **P1 points 1-3, Windows (W16, W18): substantive observation.** Cross-virtual-account observers classified live
  processes ABSENT (`ProcessHandle.of` empty on access denial); the administrator observed SAME. GAS-GB-PREP-009
  item 7. The runner's INVALID label here was a *harness defect* (exit confirmation of WinSW-launched subjects
  failed and masked the live misclassification); fixed. P1 point 5 on Windows shows the same cross-account effect.
- P1 point 6: real PID reuse not achieved on Windows within the bound (INCONCLUSIVE; simulated reuse DIFFERENT);
  Linux aborted without a recorded cause (*harness defect*: cause now recorded; re-run).
- P2 on Windows: 1, 2, 5 (release not observed), 7, 9 observed PASS; 3, 4, 8 INVALID from the WinSW exit
  confirmation defect; 6's timing included service installation (*harness defect*, fixed). P2 on Linux: 1, 2, 6
  observed PASS (/proc/locks: three POSIX READ locks), 3 INVALID, 4-9 not recorded after an abort (cause now recorded).
- Proof 2 (a), (c), (h), (i) observed PASS on all four cells; (j), (k), (o), (q) not recorded after an abort in (j)
  (*harness defect*: cause now recorded and cases guarded individually; re-run in sd-04/sd-05).
- §12.1 B observed PASS on all four cells. V-H 1-4 observed PASS where applicable (Linux: 2 not applicable).

## sd-20261202-04 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46803483057` (Gate B feasibility (guarded)), commit `ff72537`, created 2026-12-02T03:33:54Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261202-04 invoked by head commit ff725370a877903b8531cfefafadda9a1e327102
```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (5/5):

```
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_7fcb13160e, history installed_by gateb_adm_7fcb13160e, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 4272 full; 1948 full; 8092 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/5):

```
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23519-0008-7316-a82b-2924584d50b0:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23519-0008-7316-a82b-2924584d50b0:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject W2j-8 produced no line matching DONE 5 (.*)$ within PT2M; console: 04:52:45.541 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-gateb-W2j-8 - Starting...
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2351b-09c6-72d6-be2a-2e2bb4c75347:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=52196,_backendStart=2026-12-02_04:54:54.450681+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [52196] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKey3bfd3d6b4c7344b1a3e9f64b7997ba37\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKey3bfd3d6b4c7344b1a3e9f64b7997ba37\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/5):

```
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-4c867c74\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-4c867c74\filelink-12\fence, C:\gateb-work-4c867c74\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseC:135 at ItemRunner.guarded:33 at Proof1Runner.run:48
Proof 1 | (d) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseD:204 at ItemRunner.guarded:33 at Proof1Runner.run:49
Proof 1 | (l) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseL:258 at ItemRunner.guarded:33 at Proof1Runner.run:50
Proof 1 | (m) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.ServiceFreeze$RestorationFailedException: X-3 (d): no recorded pre-freeze configuration at C:\Users\RUNNER~1\AppData\Local\Temp\gateb-p1-m6548593711194111583\tool-state\service-freeze.snapshot; nothing restored at ServiceFreeze.lambda$unfreeze$1:132 at ServiceFreeze.unfreeze:131 at MaintenanceTool.x3Reopen:365 at Proof1Runner.caseM:316
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [40796] terminated by the admin role; W2: process lockHeld=true refusal=01a23518-dc4f-7c04-a45b-b98e7c2a2dbb:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23518-f795-792d-a626-78c95da7e517:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/5):

```
P1 | 4 | OBSERVED-PASS | java 2026-12-02T04:16:13.157Z -> canonical 2026-12-02T04:16:13.157Z -> timestamptz 2026-12-02T04:16:13.157Z exact; OS source Win32_Process.CreationDate raw 134406585731576320 (derived 2026-12-02T04:16:13.157632Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 11392 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=39896, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=34160, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held concurrently, acquired within 31879 ms); OS view: java.exe           pid: 39896  type: File           47C: C:\gateb-fence-4c867c74\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=4212, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], kill={afterAllExited=ACQUIRED, lastExit=NOT CONFIRMED, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=17920, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={afterAllExited=ACQUIRED, lastExit=NOT CONFIRMED, whileOneLives=REFUSED a compatible producer holds the fence}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | parent exit or child liveness not confirmed
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2351b-a346-712d-8bec-345f21c6a888, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-FAIL | 6 EDTs; prefix-first/order violations 4 [conn 23 (cmd-1): prefix statement 1 is not among the first statements: [SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [01a23518-568a-7e98-bb05-7f5645e875c6, 01a23518-5a11-77b9-9881-39b0b4d8a994], UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, outcome = ?, file_id = CAST(? AS uuid) WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [COMMITTED, NEW_CONTENT, 01a23518-5b39-7a11-be18-afb03a76bca0, 01a23518-568a-7e98-bb05-7f5645e875c6, PROMOTED, 01a23518-5a11-77b9-9881-39b0b4d8a994], INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail) SELECT ?, coalesce(max(seq), 0) + 1, ?, ?, ? FROM gas.file_operation_event WHERE operation_id = ? || [01a23518- [truncated; full text in the artifact]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-INVALID | [Web observes Worker: dead -> ABSENT (no_process_with_pid_6732); live -> ABSENT (no_process_with_pid_6732), Worker observes Web: dead -> ABSENT (no_process_with_pid_4256); live -> ABSENT (no_process_with_pid_4256), administrator observes Worker: dead -> ABSENT (no_process_with_pid_8028); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_10816); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (5/5):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.ServiceFreeze$RestorationFailedException: X-3 (d): no recorded pre-freeze configuration at /tmp/gateb-p1-m4514495151175387188/tool-state/service-freeze.snapshot; nothing restored at ServiceFreeze.lambda$unfreeze$1:132 at ServiceFreeze.unfreeze:131 at MaintenanceTool.x3Reopen:365 at Proof1Runner.caseM:316
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/5):

```
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 3519 full; 3520 full; 3522 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:875b0689d000a826, genealogy-archive=VALID /etc/machine-id sha256:875b0689d000a826, root=VALID /etc/machine-id sha256:875b0689d000a826}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:875b0689d000a826
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh1118500450548626519/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh1118500450548626519/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh1118500450548626519/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh1118500450548626519/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh1118500450548626519/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh1118500450548626519/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh1118500450548626519/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh1118500450548626519/dangling, reas [truncated; full text in the artifact]
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5456 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/5):

```
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=4498, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=4518, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=4538, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held concurrently, acquired within 309 ms); OS view: inode 4984077: 12: POSIX  ADVISORY  READ 4498 fc:00:4984077 0 EOF | 15: POSIX  ADVISORY  READ 4538 fc:00:4984077 0 EOF | 17: POSIX  ADVISORY  READ 4518 fc:00:4984077 0 EOF | 
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-4{pid=4604, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=4623, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={lastExit=parent exit 137; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=4724, account=genealogy-archive, user=genealogy-archive}: NOT CONFIRMED (parent alive=true, aliveByOs=true), exit-normal-exit-3-10{pid=4743, account=genealogy-archive, user=genealogy-archive}: NOT CONFIRMED (parent alive=true, aliveByOs=true)], normal-exit={lastExit=NOT CONFIRMED, whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=REFUSED  [truncated; full text in the artifact]
P2 | 4 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject gc-4-14 did not answer 'gc' within PT1M at Launcher.command:173 at P2Runner.point4:252 at ItemRunner.guarded:33 at P2Runner.run:78
P2 | 5 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject control-5-15 did not answer 'second-channel /srv/gateb-fence-b30b2aa4/fence-5' within PT1M at Launcher.command:173 at P2Runner.point5:296 at ItemRunner.guarded:33 at P2Runner.run:79
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject parent-10-25 did not answer 'spawn grandchild-10' within PT1M at Launcher.command:173 at P2Runner.point8:360 at ItemRunner.guarded:33 at P2Runner.run:81
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-b30b2aa4/filelink-11/fence=REFUSED symbolic link in path: /tmp/gateb-work-b30b2aa4/filelink-11/fence, /tmp/gateb-work-b30b2aa4/dirlink-11/fence-11=REFUSED symbolic link in path: /tmp/gateb-work-b30b2aa4/dirlink-11}
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_9ced150a9a, history installed_by gateb_adm_9ced150a9a, 28 migrations, admin rolsuper false
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/5):

```
F-O | paths | OBSERVED-FAIL | 6 EDTs; prefix-first/order violations 4 [conn 23 (cmd-1): prefix statement 1 is not among the first statements: [SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [01a234f9-5a33-7546-88f4-0298ac533bde, 01a234f9-5b3a-734a-ab01-0ff17b55c530], UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, file_id = CAST(? AS uuid), outcome = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [COMMITTED, 01a234f9-5bcb-7ea8-b8fa-81d0de8c0522, NEW_CONTENT, 01a234f9-5a33-7546-88f4-0298ac533bde, PROMOTED, 01a234f9-5b3a-734a-ab01-0ff17b55c530], INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail) SELECT ?, coalesce(max(seq), 0) + 1, ?, ?, ? FROM gas.file_operation_event WHERE operation_id = ? || [01a234f9- [truncated; full text in the artifact]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_3535); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_3595); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_3654); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T03:53:50.260Z -> canonical 2026-12-02T03:53:50.260Z -> timestamptz 2026-12-02T03:53:50.260Z exact; OS source /proc/3712/stat field 22 raw 23626 (derived 2026-12-02T03:53:50.260Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T03:53:50.390Z, t+1: SAME start=2026-12-02T03:53:50.390Z, t+2: SAME start=2026-12-02T03:53:50.390Z, after +90 s step: DIFFERENT start=2026-12-02T03:55:20.390Z, after stepping back: SAME, t+3: SAME start=2026-12-02T03:53:50.390Z, t+4: SAME start=2026-12-02T03:53:50.390Z, t+5: SAME start=2026-12-02T03:53:50.390Z, t+6: SAME start=2026-12-02T03:53:50.390Z, t+7: SAME start=2026-12-02T03:53:50.390Z, t+8: SAME start=2026-12-02T03:53:50.390Z, t+9: SAME start=2026-12-02T03:53:50.390Z, t+10: SAME start=2026-12-02T03:53:50.390Z, t+11: SAME start=2026-12-02T03:53:50.390Z, t+12: SAME start=2026-12-02T03:53:50.390Z, t+13: SAME start=2026-12-02T03:53:50.390Z, t+14: SAME start=2026-12-02T03:53:50.390Z, t+15: SA [truncated; full text in the artifact]
P1 | 6 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: kill exited 1: kill: (4227): No such process at Launcher.run:331 at Launcher.runChecked:337 at P1Runner.point6:288 at ItemRunner.guarded:33
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234fc-0063-71a6-8baf-fc59775cedf8, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5557] terminated by the admin role; W2: process lockHeld=true refusal=01a234f9-9ef8-7657-b468-e50d42eac9e9:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234f9-abf6-7c09-a3ad-514923aa7d95:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234f9-afe4-7f5f-b2a6-3745513f3919:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234f9-afe4-7f5f-b2a6-3745513f3919:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject W2j-8 produced no line matching DONE 5 (.*)$ within PT2M; console: 04:18:32.358 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-gateb-W2j-8 - Starting...
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a234fb-a821-7ecd-95fb-c03aab0364d2:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=5887,_backendStart=2026-12-02_04:20:37.615364+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [5887] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (5/5):

```
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_6777ba552f, history installed_by gateb_adm_6777ba552f, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 6360 full; 6172 full; 4200 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/5):

```
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23518-6591-74a8-b3b3-8dcc7df121f7:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23518-6591-74a8-b3b3-8dcc7df121f7:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject W2j-8 produced no line matching DONE 5 (.*)$ within PT2M; console: 04:52:06.353 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-gateb-W2j-8 - Starting...
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2351a-7625-761d-b087-b61afbdeab75:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=29880,_backendStart=2026-12-02_04:54:16.560154+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [29880] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKeybdac050cd54849d2ab065c73a7eb7128\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKeybdac050cd54849d2ab065c73a7eb7128\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/5):

```
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-fa8e171a\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-fa8e171a\filelink-12\fence, C:\gateb-work-fa8e171a\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseC:135 at ItemRunner.guarded:33 at Proof1Runner.run:48
Proof 1 | (d) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseD:204 at ItemRunner.guarded:33 at Proof1Runner.run:49
Proof 1 | (l) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseL:258 at ItemRunner.guarded:33 at Proof1Runner.run:50
Proof 1 | (m) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.ServiceFreeze$RestorationFailedException: X-3 (d): no recorded pre-freeze configuration at C:\Users\RUNNER~1\AppData\Local\Temp\gateb-p1-m9836279909144690066\tool-state\service-freeze.snapshot; nothing restored at ServiceFreeze.lambda$unfreeze$1:132 at ServiceFreeze.unfreeze:131 at MaintenanceTool.x3Reopen:365 at Proof1Runner.caseM:316
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [67408] terminated by the admin role; W2: process lockHeld=true refusal=01a23518-391b-7e02-98ff-7b0b1d3d7f9d:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23518-5c04-7712-bcc2-1411e7d51a10:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/5):

```
P1 | 4 | OBSERVED-PASS | java 2026-12-02T04:15:14.990Z -> canonical 2026-12-02T04:15:14.990Z -> timestamptz 2026-12-02T04:15:14.990Z exact; OS source Win32_Process.CreationDate raw 134406585149907330 (derived 2026-12-02T04:15:14.990733Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 9092 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=14424, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=65968, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held concurrently, acquired within 27498 ms); OS view: java.exe           pid: 14424  type: File           44C: C:\gateb-fence-fa8e171a\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=13196, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], kill={whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=ACQUIRED, lastExit=NOT CONFIRMED}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=57328, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=ACQUIRED, lastExit=NOT CONFIRMED}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | parent exit or child liveness not confirmed
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2351b-0f90-7474-84f1-9fee1511d418, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-FAIL | 6 EDTs; prefix-first/order violations 4 [conn 23 (cmd-1): prefix statement 1 is not among the first statements: [SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [01a23517-c4f9-7873-8971-26e0937e5313, 01a23517-c8e0-7d79-8dd9-e11727bffef0], UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, file_id = CAST(? AS uuid), outcome = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [COMMITTED, 01a23517-ca9e-772f-8aac-a3105ea71c8b, NEW_CONTENT, 01a23517-c4f9-7873-8971-26e0937e5313, PROMOTED, 01a23517-c8e0-7d79-8dd9-e11727bffef0], INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail) SELECT ?, coalesce(max(seq), 0) + 1, ?, ?, ? FROM gas.file_operation_event WHERE operation_id = ? || [01a23517- [truncated; full text in the artifact]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-INVALID | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-INVALID | [Web observes Worker: dead -> ABSENT (no_process_with_pid_4280); live -> ABSENT (no_process_with_pid_4280), Worker observes Web: dead -> ABSENT (no_process_with_pid_7956); live -> ABSENT (no_process_with_pid_7956), administrator observes Worker: dead -> ABSENT (no_process_with_pid_2964); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_8260); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (5/5):

```
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_5107); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_5167); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_5226); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T03:54:19.600Z -> canonical 2026-12-02T03:54:19.600Z -> timestamptz 2026-12-02T03:54:19.600Z exact; OS source /proc/5284/stat field 22 raw 14360 (derived 2026-12-02T03:54:19.600Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T03:54:19.720Z, t+1: SAME start=2026-12-02T03:54:19.720Z, t+2: SAME start=2026-12-02T03:54:19.720Z, after +90 s step: DIFFERENT start=2026-12-02T03:55:49.720Z, after stepping back: SAME, t+3: SAME start=2026-12-02T03:54:19.720Z, t+4: SAME start=2026-12-02T03:54:19.720Z, t+5: SAME start=2026-12-02T03:54:19.720Z, t+6: SAME start=2026-12-02T03:54:19.720Z, t+7: SAME start=2026-12-02T03:54:19.720Z, t+8: SAME start=2026-12-02T03:54:19.720Z, t+9: SAME start=2026-12-02T03:54:19.720Z, t+10: SAME start=2026-12-02T03:54:19.720Z, t+11: SAME start=2026-12-02T03:54:19.720Z, t+12: SAME start=2026-12-02T03:54:19.720Z, t+13: SAME start=2026-12-02T03:54:19.720Z, t+14: SAME start=2026-12-02T03:54:19.720Z, t+15: SA [truncated; full text in the artifact]
P1 | 6 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: kill exited 1: kill: (5811): No such process at Launcher.run:331 at Launcher.runChecked:337 at P1Runner.point6:288 at ItemRunner.guarded:33
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (4/5):

```
Proof 1 | (m) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.ServiceFreeze$RestorationFailedException: X-3 (d): no recorded pre-freeze configuration at /tmp/gateb-p1-m142997917283012297/tool-state/service-freeze.snapshot; nothing restored at ServiceFreeze.lambda$unfreeze$1:132 at ServiceFreeze.unfreeze:131 at MaintenanceTool.x3Reopen:365 at Proof1Runner.caseM:316
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:ffe3f1daf4b39299, genealogy-archive=VALID /etc/machine-id sha256:ffe3f1daf4b39299, root=VALID /etc/machine-id sha256:ffe3f1daf4b39299}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:ffe3f1daf4b39299
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh7040218265698725874/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh7040218265698725874/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh7040218265698725874/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh7040218265698725874/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh7040218265698725874/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh7040218265698725874/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh7040218265698725874/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh7040218265698725874/dangling, reas [truncated; full text in the artifact]
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/5):

```
P2 | 5 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject control-5-15 did not answer 'second-channel /srv/gateb-fence-7a0bf47a/fence-5' within PT1M at Launcher.command:173 at P2Runner.point5:296 at ItemRunner.guarded:33 at P2Runner.run:79
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject parent-10-25 did not answer 'spawn grandchild-10' within PT1M at Launcher.command:173 at P2Runner.point8:360 at ItemRunner.guarded:33 at P2Runner.run:81
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-7a0bf47a/filelink-11/fence=REFUSED symbolic link in path: /tmp/gateb-work-7a0bf47a/filelink-11/fence, /tmp/gateb-work-7a0bf47a/dirlink-11/fence-11=REFUSED symbolic link in path: /tmp/gateb-work-7a0bf47a/dirlink-11}
F-O | paths | OBSERVED-FAIL | 6 EDTs; prefix-first/order violations 4 [conn 23 (cmd-1): prefix statement 1 is not among the first statements: [SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [01a234f9-caf5-754d-a70a-99100ad2cab8, 01a234f9-cbfd-75ce-948f-6309b5685c1e], UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, outcome = ?, file_id = CAST(? AS uuid) WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [COMMITTED, NEW_CONTENT, 01a234f9-cc7a-7970-8d18-6acce1d80bcc, 01a234f9-caf5-754d-a70a-99100ad2cab8, PROMOTED, 01a234f9-cbfd-75ce-948f-6309b5685c1e], INSERT INTO gas.file_operation_event (operation_id, seq, from_state, to_state, detail) SELECT ?, coalesce(max(seq), 0) + 1, ?, ?, ? FROM gas.file_operation_event WHERE operation_id = ? || [01a234f9- [truncated; full text in the artifact]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (c) | OBSERVED-PASS | orphan backend 7022 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/5):

```
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a234fc-1717-71d5-ad15-b3642102253d:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=7454,_backendStart=2026-12-02_04:21:06.008358+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [7454] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=6073, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=6093, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=6113, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held concurrently, acquired within 309 ms); OS view: inode 4013921: 8: POSIX  ADVISORY  READ 6093 fc:00:4013921 0 EOF | 19: POSIX  ADVISORY  READ 6113 fc:00:4013921 0 EOF | 20: POSIX  ADVISORY  READ 6073 fc:00:4013921 0 EOF | 
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-4{pid=6178, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=6197, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, lastExit=parent exit 137; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=6298, account=genealogy-archive, user=genealogy-archive}: NOT CONFIRMED (parent alive=true, aliveByOs=true), exit-normal-exit-3-10{pid=6317, account=genealogy-archive, user=genealogy-archive}: NOT CONFIRMED (parent alive=true, aliveByOs=true)], normal-exit={afterAllExited=REFUSED a compatible producer holds the fence, lastExit=NOT CONFIRMED, whileOneLives=REFUSED  [truncated; full text in the artifact]
P2 | 4 | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject gc-4-14 did not answer 'gc' within PT1M at Launcher.command:173 at P2Runner.point4:252 at ItemRunner.guarded:33 at P2Runner.run:78
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a234fc-6ce9-7b75-9620-b417255ddede, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_aedbd97142, history installed_by gateb_adm_aedbd97142, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 5091 full; 5092 full; 5094 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [7120] terminated by the admin role; W2: process lockHeld=true refusal=01a234fa-0eae-78d4-a2ac-03c1076e066f:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a234fa-1b62-725b-90c3-560e4530a6ed:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a234fa-1f76-78b2-885f-e7593dfaa9db:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a234fa-1f76-78b2-885f-e7593dfaa9db:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject W2j-8 produced no line matching DONE 5 (.*)$ within PT2M; console: 04:19:00.867 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-gateb-W2j-8 - Starting...
```

**Builder's classification (sd-20261202-04, commit `ff72537`; it predates the sd-03 corrections of `e3523d1`).**
- First observations: Proof 1 (c), (d), (l) observed PASS on Linux; Proof 2 (k), (o), (q) observed PASS on Linux.
- **Prototype liveness defect** (Proof 2 (j), all cells): T-1's row wait was unbounded behind a surviving former
  backend holding O; corrected in `f4a3548` (GAS-GB-PREP-009 item 9).
- P1 point 5 on Linux observed FAIL again (clock step; item 6); Windows cross-account ABSENT again (item 7).
- *Harness defects:* sticky work directory (P2 4, 5, 8 on Linux), Proof 1 (m) cleanup, P1 6 kill (fixed in
  `f4a3548`); Proof 1 on Windows: the temporary directory was an 8.3 short path, which the fence correctly refuses as
  non-canonical (fixed: canonical real path); Windows WinSW exit confirmation (fixed in `e3523d1`, not in this run).
- F-O paths observed FAIL with 4 "prefix not among the first statements" findings: re-judged after the analyzer
  learned to separate a re-assertion of an operation already in the prefix (no new lock) from a newly locked
  operation (`f4a3548`); not dismissed.

## sd-20261202-06 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46810309897` (Gate B feasibility (guarded)), commit `b18a2a6`, created 2026-12-02T04:30:13Z, conclusion **failure**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261202-06 invoked by head commit b18a2a658eedc4348de028225f8d17a9adf42d0e
```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (5/5):

```
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_ca65c38470, history installed_by gateb_adm_ca65c38470, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 8472 full; 5940 full; 2128 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/5):

```
Proof 2 | (k) | OBSERVED-INVALID | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23544-32bb-7133-839f-7e53b32a613f:_installation_not_READY_for_this_binding,_or_the_operation_does_not_exist state=STAGED null; no effect (state STAGED, token null); the exact backend [] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKeyc17e4ce6acf8495eb84da398d9bf4e11\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKeyc17e4ce6acf8495eb84da398d9bf4e11\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/5):

```
Proof 1 | (d) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseD:204 at ItemRunner.guarded:33 at Proof1Runner.run:49
Proof 1 | (l) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseL:258 at ItemRunner.guarded:33 at Proof1Runner.run:50
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [54940] terminated by the admin role; W2: process lockHeld=true refusal=01a23543-bcbc-7359-b90c-6b424caead60:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23543-ddbb-7b1f-85d6-91a87df959a6:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23543-e740-70b3-870a-ea77474fbe03:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23543-e740-70b3-870a-ea77474fbe03:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23544-1831-79a5-a70d-be66e2c561e0:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/5):

```
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 14632 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=33156, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=26264, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [23, 21] ms; launches took 28823 ms); OS view: java.exe           pid: 33156  type: File           438: C:\gateb-fence-049c8711\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=54060, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=12300, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=NOT CONFIRMED, afterAllExited=ACQUIRED}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-049c8711\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-049c8711\filelink-12\fence, C:\gateb-work-049c8711\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseC:135 at ItemRunner.guarded:33 at Proof1Runner.run:48
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23544-9e71-7956-9b7a-cc92b615642c, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_4996); live -> ABSENT (no_process_with_pid_4996), Worker observes Web: dead -> ABSENT (no_process_with_pid_6484); live -> ABSENT (no_process_with_pid_6484), administrator observes Worker: dead -> ABSENT (no_process_with_pid_8768); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_8656); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T05:16:22.057Z -> canonical 2026-12-02T05:16:22.057Z -> timestamptz 2026-12-02T05:16:22.057Z exact; OS source Win32_Process.CreationDate raw 134406621820578430 (derived 2026-12-02T05:16:22.057843Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
```

### Shakedown / L18 (NOT GATE B EVIDENCE): failure
- step 10 `Build harness (profile gateb) and the dependency-free subject classes`: **failure**
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18:

```
no shakedown observations were recorded
```
- failure — failure:

```
Process completed with exit code 1.
```
- failure — gateb step build exited 1 (1/1):

```
----- last lines -----
wget: Failed to fetch https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (5/5):

```
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_088eea1dde, history installed_by gateb_adm_088eea1dde, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 8968 full; 6540 full; 1384 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/5):

```
Proof 2 | (k) | OBSERVED-INVALID | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23544-0676-76f5-8e9f-5b90eaa0592e:_installation_not_READY_for_this_binding,_or_the_operation_does_not_exist state=STAGED null; no effect (state STAGED, token null); the exact backend [] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKey4c3600327ab34227a10050c65acd2626\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKey4c3600327ab34227a10050c65acd2626\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/5):

```
Proof 1 | (d) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseD:204 at ItemRunner.guarded:33 at Proof1Runner.run:49
Proof 1 | (l) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseL:258 at ItemRunner.guarded:33 at Proof1Runner.run:50
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [66952] terminated by the admin role; W2: process lockHeld=true refusal=01a23543-8f08-7310-a9ce-c8c9e17e77b3:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23543-b063-72d0-b36e-49e9adfae639:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23543-ba4b-77c8-bb6b-8a98c44c13b8:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23543-ba4b-77c8-bb6b-8a98c44c13b8:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23543-ebd6-7c36-9b79-5f07d1d5fc41:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/5):

```
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 15336 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=20232, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=69600, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [22, 19] ms; launches took 23429 ms); OS view: java.exe           pid: 20232  type: File           480: C:\gateb-fence-b4283f7c\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=16940, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=52692, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=NOT CONFIRMED, afterAllExited=ACQUIRED}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-b4283f7c\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-b4283f7c\filelink-12\fence, C:\gateb-work-b4283f7c\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: M-4 refused: path is not canonical (link, junction or alias) at MaintenanceTool.m4ExcludeProducers:144 at Proof1Runner.caseC:135 at ItemRunner.guarded:33 at Proof1Runner.run:48
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23544-72bb-76e3-84ba-65a998439dd5, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_8024); live -> ABSENT (no_process_with_pid_8024), Worker observes Web: dead -> ABSENT (no_process_with_pid_7760); live -> ABSENT (no_process_with_pid_7760), administrator observes Worker: dead -> ABSENT (no_process_with_pid_9420); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_10936); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T05:16:24.481Z -> canonical 2026-12-02T05:16:24.481Z -> timestamptz 2026-12-02T05:16:24.481Z exact; OS source Win32_Process.CreationDate raw 134406621844819850 (derived 2026-12-02T05:16:24.481985Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (5/5):

```
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh8783016161086749314/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh8783016161086749314/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh8783016161086749314/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh8783016161086749314/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh8783016161086749314/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh8783016161086749314/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh8783016161086749314/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh8783016161086749314/dangling, reas [truncated; full text in the artifact]
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2352f-4808-738a-9b2e-2cacb873e8fe, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/5):

```
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-4{pid=4865, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=4884, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fence, lastExit=parent exit 137; OS enumeration: pid absent}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=4985, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent, exit-normal-exit-3-10{pid=5004, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent], normal-exit={afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fe [truncated; full text in the artifact]
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-02T05:15:55.037940185Z DONE gc gc pressure applied, 6949232 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: RELEASE OBSERVED after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: ACQUIRED). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-87dc2658/filelink-12/fence=REFUSED symbolic link in path: /tmp/gateb-work-87dc2658/filelink-12/fence, /tmp/gateb-work-87dc2658/dirlink-12/fence-12=REFUSED symbolic link in path: /tmp/gateb-work-87dc2658/dirlink-12}
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:00e3730e407e8ed7, genealogy-archive=VALID /etc/machine-id sha256:00e3730e407e8ed7, root=VALID /etc/machine-id sha256:00e3730e407e8ed7}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:00e3730e407e8ed7
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/5):

```
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_3801); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_3861); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_3920); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T04:57:37.450Z -> canonical 2026-12-02T04:57:37.450Z -> timestamptz 2026-12-02T04:57:37.450Z exact; OS source /proc/3978/stat field 22 raw 75945 (derived 2026-12-02T04:57:37.450Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T04:57:37.580Z, t+1: SAME start=2026-12-02T04:57:37.580Z, t+2: SAME start=2026-12-02T04:57:37.580Z, after +90 s step: DIFFERENT start=2026-12-02T04:59:07.580Z, after stepping back: SAME, t+3: SAME start=2026-12-02T04:57:37.580Z, t+4: SAME start=2026-12-02T04:57:37.580Z, t+5: SAME start=2026-12-02T04:57:37.580Z, t+6: SAME start=2026-12-02T04:57:37.580Z, t+7: SAME start=2026-12-02T04:57:37.580Z, t+8: SAME start=2026-12-02T04:57:37.580Z, t+9: SAME start=2026-12-02T04:57:37.580Z, t+10: SAME start=2026-12-02T04:57:37.580Z, t+11: SAME start=2026-12-02T04:57:37.580Z, t+12: SAME start=2026-12-02T04:57:37.580Z, t+13: SAME start=2026-12-02T04:57:37.580Z, t+14: SAME start=2026-12-02T04:57:37.580Z, t+15: SA [truncated; full text in the artifact]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; reuse was achieved but the reusing process ended before the observation; REAL reuse NOT ACHIEVED for pid 4506 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=4760, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=4780, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=4800, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held at once; each holder's own wait from start to lock [13, 13, 11] ms; launches took 310 ms); OS view: inode 4732985: 2: POSIX  ADVISORY  READ 4780 08:01:4732985 0 EOF | 3: POSIX  ADVISORY  READ 4800 08:01:4732985 0 EOF | 4: POSIX  ADVISORY  READ 4760 08:01:4732985 0 EOF | 
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/5):

```
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_eb9b642dba, history installed_by gateb_adm_eb9b642dba, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 3785 full; 3786 full; 3788 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5808 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/5):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5952] terminated by the admin role; W2: process lockHeld=true refusal=01a2352e-ca9f-7746-a2de-cf1d895039ab:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a2352e-dca0-713a-9751-014c37555a69:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a2352e-e1f6-774f-9f98-721f1a3bf34d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a2352e-e1f6-774f-9f98-721f1a3bf34d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a2352f-04da-79cd-900a-9dc8472d7736:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-INVALID | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2352f-1914-7f6b-9b1e-07c8b25d4d61:_installation_not_READY_for_this_binding,_or_the_operation_does_not_exist state=STAGED null; no effect (state STAGED, token null); the exact backend [] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
```

**Builder's classification (sd-20261202-06, commit `b18a2a6`).**
- **Corrections confirmed:** Proof 2 (j) observed PASS on the cells that ran (bounded T-1 reaches the reclaim's 55P03
  refusal; no termination; stale EDT rolled back; one reclaim afterwards). WinSW exit confirmation works (P2 8 observed
  PASS on Windows). On L16 every implemented case other than P1 5, P1 6 and Proof 2 (k) was observed PASS, including
  P2 1-9, Proof 1 (c), (d), (l), (m), Proof 2 (a), (c), (h), (i), (j), (o), (q), §12.1 B, F-T, V-R and V-H 1-4.
- **Substantive observations confirmed:** P1 1-3 Windows now reported FAIL (cross-virtual-account ABSENT;
  GAS-GB-PREP-009 item 7); P1 5 Linux FAIL (clock step; item 6).
- *Infrastructure:* L18 could not download the Maven wrapper distribution from Maven Central (no observation).
- *Harness:* Proof 2 (k): the bounded T-1 `lock_timeout` also bounded the barrier's advisory wait, so the server
  aborted before the client's socket timeout and the unknown-outcome condition did not arise (INVALID); the case now
  sets the subject's acquire bound above the socket timeout (disclosed). P1 6 Linux: the reusing `sleep` held the
  harness's output pipe (fixed). Proof 1 on Windows: 8.3 temp path (fixed in `7c473a5`, after this run).
- F-O paths observed INCONCLUSIVE: **no prefix-first or ordering violation** in 6 EDTs after the analyzer refinement;
  13 writes of `gas.file_operation` outside the recognised classes and U release not exercised. The records now name
  examples of the unclassified writes.

## sd-20261202-07 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE

Workflow run `46821231227` (Gate B feasibility (guarded)), commit `3579473`, created 2026-12-02T06:00:03Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261202-07 invoked by head commit 35794733d5b2ac90d9796f279d913ecb98cf455a
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (5/5):

```
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKeyd9e5c53ec7e84683a889a9e45eac06c4\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_5d62460365, history installed_by gateb_adm_5d62460365, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 1484 full; 3832 full; 6012 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/5):

```
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a2357d-c9c3-74a0-af75-2e63f5b09a83:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a2357d-c9c3-74a0-af75-2e63f5b09a83:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a2357d-f3dd-7881-b117-84caaebd64f3:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2357e-0bcc-7dea-adc2-80b625e06d30:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=38228,_backendStart=2026-12-02_06:43:03.011078+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [38228] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKeyd9e5c53ec7e84683a889a9e45eac06c4\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/5):

```
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-c98e8d1f\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-c98e8d1f\filelink-12\fence, C:\gateb-work-c98e8d1f\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-PASS | orphan backend 34424 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [30316] terminated by the admin role; W2: process lockHeld=true refusal=01a2357d-a67f-7d6e-992e-96d7dc3402f3:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a2357d-c19e-7c0f-8332-768850cce8ef:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/5):

```
P1 | 4 | OBSERVED-PASS | java 2026-12-02T06:20:32.502Z -> canonical 2026-12-02T06:20:32.502Z -> timestamptz 2026-12-02T06:20:32.502Z exact; OS source Win32_Process.CreationDate raw 134406660325021540 (derived 2026-12-02T06:20:32.502154Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 16752 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=31728, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=70072, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [28, 15] ms; launches took 35618 ms); OS view: java.exe           pid: 31728  type: File           480: C:\gateb-fence-c98e8d1f\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=25040, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=20236, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={afterAllExited=ACQUIRED, lastExit=NOT CONFIRMED, whileOneLives=REFUSED a compatible producer holds the fence}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2357e-9463-7093-ab45-d326d1a2e660, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13 e.g. [conn 14 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, target_generation = ?, quarantine_path = ?, target_created = ?, target_path = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTING, 2, qu..., conn 18 (cmd-1, AUTOCOMMIT): [UPDATE gas.file_operation SET attempts = attempts + 1, updated_at = clock_timestamp() WHERE operation_id = ? || [01a2357d-29f7-7905-b381-01faa2a2dd8b]], conn 20 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTED, 01a2357d-29f7-7905-b381-01faa2a2dd8b, PROMOTING, 01a2357d-2ccb-718c-878d-3cd2f57749aa],...]; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_1408); live -> ABSENT (no_process_with_pid_1408), Worker observes Web: dead -> ABSENT (no_process_with_pid_7096); live -> ABSENT (no_process_with_pid_7096), administrator observes Worker: dead -> ABSENT (no_process_with_pid_11256); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_11644); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (5/5):

```
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_5103); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_5163); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_5222); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T06:02:03.900Z -> canonical 2026-12-02T06:02:03.900Z -> timestamptz 2026-12-02T06:02:03.900Z exact; OS source /proc/5280/stat field 22 raw 27890 (derived 2026-12-02T06:02:03.900Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T06:02:04.030Z, t+1: SAME start=2026-12-02T06:02:04.030Z, t+2: SAME start=2026-12-02T06:02:04.030Z, after +90 s step: DIFFERENT start=2026-12-02T06:03:34.030Z, after stepping back: SAME, t+3: SAME start=2026-12-02T06:02:04.030Z, t+4: SAME start=2026-12-02T06:02:04.030Z, t+5: SAME start=2026-12-02T06:02:04.030Z, t+6: SAME start=2026-12-02T06:02:04.030Z, t+7: SAME start=2026-12-02T06:02:04.030Z, t+8: SAME start=2026-12-02T06:02:04.030Z, t+9: SAME start=2026-12-02T06:02:04.030Z, t+10: SAME start=2026-12-02T06:02:04.030Z, t+11: SAME start=2026-12-02T06:02:04.030Z, t+12: SAME start=2026-12-02T06:02:04.030Z, t+13: SAME start=2026-12-02T06:02:04.030Z, t+14: SAME start=2026-12-02T06:02:04.030Z, t+15: SAME start=2026-12-02T06:02:04.030Z, t+16: SAME start=2026-12-02T06:02:04.030Z, t+17: SAME start=2026-12-02T06:02:04.030Z, t+18: SAME start=2026-12-02T06:02:04.030Z, t+19: SAME start=2026-12-02T06:02:04.030Z]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 5815: recorded (dead) process classified DIFFERENT
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (4/5):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:ffe3f1daf4b39299, genealogy-archive=VALID /etc/machine-id sha256:ffe3f1daf4b39299, root=VALID /etc/machine-id sha256:ffe3f1daf4b39299}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:ffe3f1daf4b39299
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh4412907502959487034/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh4412907502959487034/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh4412907502959487034/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh4412907502959487034/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh4412907502959487034/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh4412907502959487034/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh4412907502959487034/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh4412907502959487034/dangling, reason=dangling symbolic link]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/5):

```
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-02T06:05:15.316283688Z DONE gc gc pressure applied, 6869120 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: RELEASE OBSERVED after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: ACQUIRED). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-9026dc88/filelink-12/fence=REFUSED symbolic link in path: /tmp/gateb-work-9026dc88/filelink-12/fence, /tmp/gateb-work-9026dc88/dirlink-12/fence-12=REFUSED symbolic link in path: /tmp/gateb-work-9026dc88/dirlink-12}
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13 e.g. [conn 14 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, target_generation = ?, quarantine_path = ?, target_created = ?, target_path = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTING, 2, qu..., conn 18 (cmd-1, AUTOCOMMIT): [UPDATE gas.file_operation SET attempts = attempts + 1, updated_at = clock_timestamp() WHERE operation_id = ? || [01a2355b-9ed8-7195-a199-07cafb5e538b]], conn 20 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTED, 01a2355b-9ed8-7195-a199-07cafb5e538b, PROMOTING, 01a2355b-9fea-737c-ac1b-32d804c4e512],...]; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (c) | OBSERVED-PASS | orphan backend 6933 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/5):

```
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2355c-2a12-7828-b973-fcdb8ad7c00f:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=7386,_backendStart=2026-12-02_06:06:02.324016+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [7386] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=5875, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=5894, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=5914, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held at once; each holder's own wait from start to lock [9, 8, 8] ms; launches took 308 ms); OS view: inode 4013921: 1: POSIX  ADVISORY  READ 5875 fc:00:4013921 0 EOF | 8: POSIX  ADVISORY  READ 5914 fc:00:4013921 0 EOF | 22: POSIX  ADVISORY  READ 5894 fc:00:4013921 0 EOF | 
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-4{pid=5980, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=5999, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={lastExit=parent exit 137; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=6100, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent, exit-normal-exit-3-10{pid=6119, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent], normal-exit={lastExit=parent exit 0; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence, afterAllExited=ACQUIRED}}
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2355c-808a-7028-bfbc-43728f6f5f64, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_fe09f5c1ea, history installed_by gateb_adm_fe09f5c1ea, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 5087 full; 5088 full; 5090 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [7077] terminated by the admin role; W2: process lockHeld=true refusal=01a2355b-e6df-7576-b3dd-d72003739189:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a2355b-f3e3-7b8a-9323-1057fdfab18a:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a2355b-f7c8-7cc6-819a-b9a7e5db5d3d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a2355b-f7c8-7cc6-819a-b9a7e5db5d3d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a2355c-1747-7c59-941f-50fbab08adb0:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (5/5):

```
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid=VALID 0123456789abcdef0123456789abcdef, missing=Refused[source=/tmp/gateb-vh9106991390803000643/missing, reason=missing or not a regular file], empty=Refused[source=/tmp/gateb-vh9106991390803000643/empty, reason=empty], uninitialized=Refused[source=/tmp/gateb-vh9106991390803000643/uninit, reason=uninitialized (first boot not complete)], malformed (31 hex)=Refused[source=/tmp/gateb-vh9106991390803000643/short, reason=malformed], malformed (upper case)=Refused[source=/tmp/gateb-vh9106991390803000643/upper, reason=malformed], all zero=Refused[source=/tmp/gateb-vh9106991390803000643/zero, reason=all-zero identifier], unreadable (mode 000, non-root reader)=Refused[source=/tmp/gateb-vh9106991390803000643/unreadable, reason=unreadable: AccessDeniedException], dangling link=Refused[source=/tmp/gateb-vh9106991390803000643/dangling, reason=dangling symbolic link]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5364 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/5):

```
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: RELEASE OBSERVED after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: ACQUIRED). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-858ba8e2/filelink-12/fence=REFUSED symbolic link in path: /tmp/gateb-work-858ba8e2/filelink-12/fence, /tmp/gateb-work-858ba8e2/dirlink-12/fence-12=REFUSED symbolic link in path: /tmp/gateb-work-858ba8e2/dirlink-12}
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_2b944e84aa, history installed_by gateb_adm_2b944e84aa, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 3534 full; 3535 full; 3537 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
V-H | 1 | OBSERVED-PASS | 3 reads by [runner (as runner), genealogy-archive (as genealogy-archive), root (as root)] all VALID and equal; values recorded as SHA-256 prefixes: {runner=VALID /etc/machine-id sha256:875b0689d000a826, genealogy-archive=VALID /etc/machine-id sha256:875b0689d000a826, root=VALID /etc/machine-id sha256:875b0689d000a826}
V-H | 2 | OBSERVED-NOT_RUN | Windows-only test point (reg.exe read path); not applicable on Linux
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; real /etc/machine-id VALID sha256:875b0689d000a826
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/5):

```
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-02T06:02:36.450Z, t+1: SAME start=2026-12-02T06:02:36.450Z, t+2: SAME start=2026-12-02T06:02:36.450Z, after +90 s step: DIFFERENT start=2026-12-02T06:04:06.450Z, after stepping back: SAME, t+3: SAME start=2026-12-02T06:02:36.450Z, t+4: SAME start=2026-12-02T06:02:36.450Z, t+5: SAME start=2026-12-02T06:02:36.450Z, t+6: SAME start=2026-12-02T06:02:36.450Z, t+7: SAME start=2026-12-02T06:02:36.450Z, t+8: SAME start=2026-12-02T06:02:36.450Z, t+9: SAME start=2026-12-02T06:02:36.450Z, t+10: SAME start=2026-12-02T06:02:36.450Z, t+11: SAME start=2026-12-02T06:02:36.450Z, t+12: SAME start=2026-12-02T06:02:36.450Z, t+13: SAME start=2026-12-02T06:02:36.450Z, t+14: SAME start=2026-12-02T06:02:36.450Z, t+15: SAME start=2026-12-02T06:02:36.450Z, t+16: SAME start=2026-12-02T06:02:36.450Z, t+17: SAME start=2026-12-02T06:02:36.450Z, t+18: SAME start=2026-12-02T06:02:36.450Z, t+19: SAME start=2026-12-02T06:02:36.450Z]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 4252: recorded (dead) process classified DIFFERENT
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=4312, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=4331, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=4351, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held at once; each holder's own wait from start to lock [7, 10, 8] ms; launches took 306 ms); OS view: inode 4984077: 9: POSIX  ADVISORY  READ 4351 fc:00:4984077 0 EOF | 10: POSIX  ADVISORY  READ 4331 fc:00:4984077 0 EOF | 11: POSIX  ADVISORY  READ 4312 fc:00:4984077 0 EOF | 
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-4{pid=4416, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=4435, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={lastExit=parent exit 137; OS enumeration: pid absent, afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=4536, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent, exit-normal-exit-3-10{pid=4555, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent], normal-exit={lastExit=parent exit 0; OS enumeration: pid absent, afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fence}}
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-02T06:05:47.175236456Z DONE gc gc pressure applied, 6869120 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/5):

```
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13 e.g. [conn 14 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, target_generation = ?, quarantine_path = ?, target_created = ?, target_path = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTING, 2, qu..., conn 18 (cmd-1, AUTOCOMMIT): [UPDATE gas.file_operation SET attempts = attempts + 1, updated_at = clock_timestamp() WHERE operation_id = ? || [01a2355c-1b08-78a3-9498-bb920cdba5e8]], conn 20 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTED, 01a2355c-1b08-78a3-9498-bb920cdba5e8, PROMOTING, 01a2355c-1bf3-7b6e-bd75-b309dfacbe3b],...]; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_3550); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_3610); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_3669); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-02T06:02:36.330Z -> canonical 2026-12-02T06:02:36.330Z -> timestamptz 2026-12-02T06:02:36.330Z exact; OS source /proc/3727/stat field 22 raw 44333 (derived 2026-12-02T06:02:36.330Z)
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2355c-fad6-78d6-a40c-75888f18fcdf, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5508] terminated by the admin role; W2: process lockHeld=true refusal=01a2355c-6260-7c1f-8426-29a302eca3a6:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a2355c-6ee2-736c-beed-0a45b27fe617:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a2355c-72a8-70a2-ac0f-f78927b00537:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a2355c-72a8-70a2-ac0f-f78927b00537:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a2355c-9253-72f0-af56-828cfac18953:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2355c-a553-7c48-b32c-d6fa4ff9f1f7:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=5822,_backendStart=2026-12-02_06:06:33.879801+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [5822] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (5/5):

```
V-H | 3 | OBSERVED-PASS | format validation: the well-formed value is accepted; absent key and value (real reg.exe failures): Refused[source=HKLM\SOFTWARE\GatebAbsentKey339bc77c999c450e912d03b1b96b4f65\MachineGuid (64-bit view), reason=reg.exe exit status 1]; Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]. Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real source's ACL is not modified
V-H | 4 | OBSERVED-PASS | every invalid case refused: {valid upper-case GUID=VALID 0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d, empty=Refused[source=recorded reg.exe output, reason=empty], malformed=Refused[source=recorded reg.exe output, reason=malformed], wrong type=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output], two values=Refused[source=recorded reg.exe output, reason=more than one MachineGuid value in output], all zero=Refused[source=recorded reg.exe output, reason=all-zero identifier], no output=Refused[source=recorded reg.exe output, reason=no REG_SZ MachineGuid value in output]}
V-H | 5 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-H | 6 | OBSERVED-NOT_RUN | runs only in the owner-hosted V-H VMs (installation not yet authorized)
V-R | 1 | OBSERVED-PASS | schema owner gateb_adm_7a580d22b8, history installed_by gateb_adm_7a580d22b8, 28 migrations, admin rolsuper false
V-R | 2 | OBSERVED-PASS | installation_state update Attempt[ok=true, sqlState=null, detail=ok]; receipt insert Attempt[ok=true, sqlState=null, detail=ok] (both rolled back)
V-R | 3 | OBSERVED-PASS | LOGIN Attempt[ok=true, sqlState=null, detail=ok], NOLOGIN Attempt[ok=true, sqlState=null, detail=ok], LOGIN Attempt[ok=true, sqlState=null, detail=ok]; rolcanlogin true
V-R | 4 | OBSERVED-PASS | pid, backend_start, role and state of runtime, runtime (same role) and second-installation backends: 568 full; 1316 full; 1220 full; 
V-R | 5 | OBSERVED-PASS | own runtime backend terminated: Attempt[ok=true, sqlState=null, detail=true]; other installation's backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to terminate process]; observer backend: Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to cancel query]
V-R | N | OBSERVED-PASS | forbidden runtime capabilities all refused; pg_signal_backend member false; same-role signalling recorded: Attempt[ok=true, sqlState=null, detail=true]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/5):

```
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a2357c-c8eb-7efd-af92-e0eafdfd1d9a:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a2357c-c8eb-7efd-af92-e0eafdfd1d9a:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a2357c-f46c-7783-a71a-105878a0d752:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a2357d-0cbd-7094-996d-be6d5530271c:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=13848,_backendStart=2026-12-02_06:41:57.64718+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [13848] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (d) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (l) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (m) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (p) | OBSERVED-NOT_RUN | runner not implemented
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
V-H | 1 | OBSERVED-PASS | 3 reads by [NT SERVICE\GasGatebVhWeb (as GasGatebVhWeb), NT SERVICE\GasGatebVhWorker (as GasGatebVhWorker), runneradmin (as runneradmin)] all VALID and equal; values recorded as SHA-256 prefixes: {NT SERVICE\GasGatebVhWeb=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, NT SERVICE\GasGatebVhWorker=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd, runneradmin=VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd}
V-H | 2 | OBSERVED-PASS | reg.exe read path: real source VALID HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid (64-bit view) sha256:3c40d786c73bccbd; absent key Refused[source=HKLM\SOFTWARE\GatebAbsentKey339bc77c999c450e912d03b1b96b4f65\MachineGuid (64-bit view), reason=reg.exe exit status 1]; absent value Refused[source=HKLM\SOFTWARE\Microsoft\Cryptography\GatebAbsentValue (64-bit view), reason=reg.exe exit status 1]
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/5):

```
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-d3455ee8\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-d3455ee8\filelink-12\fence, C:\gateb-work-d3455ee8\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-PASS | orphan backend 48768 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (e) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (f) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (h) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (i) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (j) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (n) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (o) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [36332] terminated by the admin role; W2: process lockHeld=true refusal=01a2357c-a568-7531-aed2-5746e7817d44:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a2357c-c0c8-7b1a-953f-58800ed90d35:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/5):

```
P1 | 4 | OBSERVED-PASS | java 2026-12-02T06:19:22.398Z -> canonical 2026-12-02T06:19:22.398Z -> timestamptz 2026-12-02T06:19:22.398Z exact; OS source Win32_Process.CreationDate raw 134406659623986870 (derived 2026-12-02T06:19:22.398687Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (5 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT]
P1 | 6 | OBSERVED-INCONCLUSIVE | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse NOT ACHIEVED for pid 16424 within the bound (reported; simulated reuse stands)
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=23680, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=71476, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [21, 15] ms; launches took 22570 ms); OS view: java.exe           pid: 23680  type: File           488: C:\gateb-fence-d3455ee8\fence-1
P2 | 3 | OBSERVED-INVALID | exit not confirmed by the parent and the OS: {kill-earlierExits=[exit-kill-2-3{pid=64728, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=8, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: NOT CONFIRMED (parent alive=false, aliveByOs=false)], normal-exit={afterAllExited=ACQUIRED, whileOneLives=REFUSED a compatible producer holds the fence, lastExit=NOT CONFIRMED}}
P2 | 4 | OBSERVED-INVALID | producer liveness during the check not confirmed (gc true, hook true, partial true, exit false)
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={maintenance=REFUSED fence object unreadable: NoSuchFileException, producerStartup=REFUSED fence object unreadable: NoSuchFileException}, replaced={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={maintenance=REFUSED fence object replaced or re-created: not the provisioned object, producerStartup=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a2357d-98d9-7024-8e51-ffdec721f456, reclaim events 1
12.1 | A | OBSERVED-NOT_RUN | runner not implemented
12.1 | C | OBSERVED-NOT_RUN | runner not implemented
F-O | paths | OBSERVED-INCONCLUSIVE | 6 EDTs; prefix-first/order violations 0; unclassified O writes 13 e.g. [conn 14 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL, target_generation = ?, quarantine_path = ?, target_created = ?, target_path = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTING, 2, qu..., conn 18 (cmd-1, AUTOCOMMIT): [UPDATE gas.file_operation SET attempts = attempts + 1, updated_at = clock_timestamp() WHERE operation_id = ? || [01a2357c-10e9-794a-9740-7a3d30a7033b]], conn 20 (cmd-1, COMMIT): [UPDATE gas.file_operation SET state = ?, updated_at = clock_timestamp(), blocked_reason = NULL WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTED, 01a2357c-10e9-794a-9740-7a3d30a7033b, PROMOTING, 01a2357c-13ce-75e6-9573-66b992ecb8b3],...]; classes {token transaction (T-1 / T-4 / T-6, outermost)=9, EDT with O prefix (1 row)=4, re-assertion of an operation already in the prefix=2, EDT with O prefix (2 rows)=2, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]
F-O | opposite | OBSERVED-NOT_RUN | runner not implemented
F-O | renewal | OBSERVED-NOT_RUN | runner not implemented
F-O | stale-cas | OBSERVED-NOT_RUN | runner not implemented
F-O | late | OBSERVED-NOT_RUN | runner not implemented
F-T | nested-tx | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | nested-edt | OBSERVED-PASS | T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after the outer transaction committed
F-T | outermost | OBSERVED-PASS | T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a changed interval and T-1 on a set token changed nothing
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_9408); live -> ABSENT (no_process_with_pid_9408), Worker observes Web: dead -> ABSENT (no_process_with_pid_7288); live -> ABSENT (no_process_with_pid_7288), administrator observes Worker: dead -> ABSENT (no_process_with_pid_11072); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_11828); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
```

**Builder's classification (sd-20261202-07, commit `3579473`; final run of this assignment).**
- **Linux (L16, L18):** every implemented case observed PASS except P1 5 (substantive clock-step observation, item 6)
  and F-O paths (INCONCLUSIVE: no prefix-first or ordering violation in 6 EDTs; U release not exercised; 13 writes the
  analyzer did not classify). P1 6 now achieves real PID reuse and Proof 2 (k) passes.
- **Windows (W16, W18):** every implemented case observed PASS except P1 1-3 and 5 (substantive cross-account
  observation, item 7), P1 6 INCONCLUSIVE (real reuse not achieved within the bound; simulated reuse classified
  DIFFERENT), F-O paths as on Linux, and P2 3 and 4 INVALID.
- *Open harness defect:* on Windows, exit confirmation after a **normal or shutdown-hook exit** of a WinSW-launched
  subject is not established (kills are confirmed through the SCM); P2 3 and 4 stay INVALID there until fixed.
- *Analyzer defect (fixed after this run, `gateb.fo.FoAnalyzer`, self-checked, not yet re-run):* single-statement EDTs
  whose predicate PgJDBC renders as `effect_interval_id = CAST(? AS uuid)` were left unclassified; and an autocommit
  `attempts = attempts + 1` write on one operation is now counted as a terminal single-row bookkeeping write and named
  for the §5.4.2 inventory (Gate C) rather than left unclassified.


## sd-20261203-08 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE
Workflow run `47049107643` (Gate B feasibility (guarded)), commit `1201929b53703d4d69a96b5242a1d269c6cd04c5`, created 2026-12-03T06:19:05Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261203-08 invoked by head commit 1201929b53703d4d69a96b5242a1d269c6cd04c5
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (4/4):

```
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone [INVALID: backend held alive not established in [ENTER_OFFLINE/terminate, ENTER_OFFLINE/release, REBIND/terminate, REBIND/release, READY/terminate, READY/release]] :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/4956ffd2-8ffb-4240-8126-aede6fd671bc <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/53adab64-9202-4c8b-b233-cd09e333c7c3 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned 838b8c8b-83f4-4302-9f8b-0f412ada6e67], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned 838b8c8b-83f4-4302-9f8b-0f412ada6e67> | ENTER_OFFLINE/release: NOT ESTABLISHED fresh read while alive [step [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/4):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 736ea487-5bbd-4484-bd77-59c224d0a4d6; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/736ea487-5bbd-4484-bd77-59c224d0a4d6 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt a19bda09-8377-491f-88b0-3f307291e8b2; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/a19bda09-8377-491f-88b0-3f307291e8b2 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt d537f835-8cdb-4cae-ab95-bb0f7cdc0ab1; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/d537f835-8cdb-4cae-ab95-bb0f7cdc0ab1 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/6d6888c7-3f5b-4b7f-8391-79d015eb26f9 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-INVALID | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone [INVALID: backend held alive not established in [READY/terminate, READY/release]] :: READY/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> | READY/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [4eaa13a7-fdb8-4aa7-abed-8ca9785da5b9 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/4):

```
Proof 1 | (f) | OBSERVED-INVALID | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY [INVALID: backend held alive not established in [REBIND/terminate, REBIND/release]] :: REBIND/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-71ec8fb848-rebound (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/1ea81c1c-3aa4-42be-b167-5d7df8b9098c <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/c91c9355-dc70-485b-b8cf-9f5e7f29a8a3 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/4):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23a92-b6dc-7545-bb95-aa1465dabf6d, reclaim events 1
12.1 | A | OBSERVED-INVALID | run success: A-1 not established: repairs [01a23a92-bd64-7794-b3cf-0ad88b2a476a] || run timeout: A-1 not established: repairs [01a23a93-127b-72c1-8f4e-dd6855bbc4bd]
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established
F-O | paths | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: new row for relation "file_operation" violates check constraint "file_operation_check1"
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 5199, blocked by {5187}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {5242}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {5339}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-INVALID | EDT first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true || CAS first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "physical_location_owner" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 6781 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql

```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/4):

```
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone [INVALID: backend held alive not established in [ENTER_OFFLINE/terminate, ENTER_OFFLINE/release, REBIND/terminate, REBIND/release, READY/terminate, READY/release]] :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/61dfbc9e-c5fd-4da4-9906-e666eb6a6d21 <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/c9e16e08-dda0-415e-8fdc-f739d81f40aa | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned 686cfff1-1df4-4f2d-a918-139abf73a493], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned 686cfff1-1df4-4f2d-a918-139abf73a493> | ENTER_OFFLINE/release: NOT ESTABLISHED fresh read while alive [step [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/4):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 40318d7d-bc4f-42bf-a4a2-c8efd0bc8fc4; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/40318d7d-bc4f-42bf-a4a2-c8efd0bc8fc4 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 2f7b395a-f106-4ce3-ac50-f5563e4018f3; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/2f7b395a-f106-4ce3-ac50-f5563e4018f3 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 6d35e551-2bf8-4e4e-88f7-b59ebf56beb7; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/6d35e551-2bf8-4e4e-88f7-b59ebf56beb7 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/7f2f0b98-ab08-4ecf-b2ea-63db94b46213 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-INVALID | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone [INVALID: backend held alive not established in [READY/terminate, READY/release]] :: READY/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> | READY/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [398bd0d7-a519-456c-83f5-f4e26a793669 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/4):

```
Proof 1 | (f) | OBSERVED-INVALID | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY [INVALID: backend held alive not established in [REBIND/terminate, REBIND/release]] :: REBIND/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-267bc315b5-rebound (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/dc232433-abc5-4bd5-b055-273461d56cf1 <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/486667c7-9a46-4d6a-ada4-1885a4164f68 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/4):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23a9c-415b-7108-97f0-d9aba2988a25, reclaim events 1
12.1 | A | OBSERVED-INVALID | run success: A-1 not established: repairs [01a23a9c-588e-76f8-b4e4-4559b7db3761] || run timeout: A-1 not established: repairs [01a23a9c-cfd2-7b34-8672-b597f8dda87b]
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established
F-O | paths | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: new row for relation "file_operation" violates check constraint "file_operation_check1"
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 9028, blocked by {8660}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {10028}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {7736}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-INVALID | EDT first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true || CAS first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "physical_location_owner" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 7080 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql

```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/4):

```
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23a92-9802-79b4-8a03-0d75c84afe29, reclaim events 1
12.1 | A | OBSERVED-INVALID | run success: A-1 not established: repairs [01a23a92-a0f4-7bb6-ab60-17d9e41996b2] || run timeout: A-1 not established: repairs [01a23a92-f814-71fc-9d26-48c4b996d606]
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/4):

```
Proof 1 | (j) | OBSERVED-INVALID | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone [INVALID: backend held alive not established in [READY/terminate, READY/release]] :: READY/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> | READY/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [8f2e353c-688d-4027-a68f-2656db8e1a3c (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone [INVALID: backend held alive not established in [ENTER_OFFLINE/terminate, ENTER_OFFLINE/release, REBIND/terminate, REBIND/release, READY/terminate, READY/release]] :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/542a3c13-2e69-4697-9c96-89ea0fc216e9 <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/e2703d05-328f-4df3-8a4f-30f0a62ad696 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned 48bf7923-2680-4707-8f54-34ef846f1ecf], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned 48bf7923-2680-4707-8f54-34ef846f1ecf> | ENTER_OFFLINE/release: NOT ESTABLISHED fresh read while alive [step [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/4):

```
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/900225a3-434f-458a-8b16-a9c84ad7598a <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/f55bfceb-2b28-4136-bd59-15b645bc8100 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 0382be31-7a58-4610-82e1-5beb133fd2d2; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/0382be31-7a58-4610-82e1-5beb133fd2d2 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 9d501bea-f718-4384-8aec-8d1798675134; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/9d501bea-f718-4384-8aec-8d1798675134 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 1fe08420-4bd9-4b8d-9be2-29ec5d0dc055; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/1fe08420-4bd9-4b8d-9be2-29ec5d0dc055 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/f3450c6e-71ad-46df-a738-67199439662f X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/4):

```
F-O | paths | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: new row for relation "file_operation" violates check constraint "file_operation_check1"
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 3894, blocked by {3883}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {3935}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {4033}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-INVALID | EDT first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true || CAS first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "physical_location_owner" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5438 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-INVALID | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY [INVALID: backend held alive not established in [REBIND/terminate, REBIND/release]] :: REBIND/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-cc39aaec5d-rebound (receipts: OD-5 dedicated-table stand-in)

```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/4):

```
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone [INVALID: backend held alive not established in [ENTER_OFFLINE/terminate, ENTER_OFFLINE/release, REBIND/terminate, REBIND/release, READY/terminate, READY/release]] :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/291a1c36-4a45-4c77-8328-952c2d3899e3 <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/3562c4d8-c88c-4137-9d74-9a73cbcc5e57 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned f023deba-10f9-4a5d-9507-3089d6044c44], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned f023deba-10f9-4a5d-9507-3089d6044c44> | ENTER_OFFLINE/release: NOT ESTABLISHED fresh read while alive [step [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/4):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt b38e6274-7451-4726-96db-7ac4a80821c0; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/b38e6274-7451-4726-96db-7ac4a80821c0 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt fd6f28f4-f360-41a1-93ba-88d596c1268c; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/fd6f28f4-f360-41a1-93ba-88d596c1268c X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 225d71db-889b-4512-b3d0-8ccb4d14af6b; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/225d71db-889b-4512-b3d0-8ccb4d14af6b X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/ebff71bf-ef63-42f9-b42d-d5ba17dc9de8 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-INVALID | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone [INVALID: backend held alive not established in [READY/terminate, READY/release]] :: READY/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> | READY/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned x2], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned x2> (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [c340894f-78c3-409d-b431-b484686b09d9 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/4):

```
Proof 1 | (f) | OBSERVED-INVALID | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY [INVALID: backend held alive not established in [REBIND/terminate, REBIND/release]] :: REBIND/terminate: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/release: NOT ESTABLISHED fresh read while alive [step finished without reaching the barrier: returned rebind], decision requested while alive null, decided null;  <step finished without reaching the barrier: returned rebind> | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-77b4eeb57b-rebound (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/8a82e6df-38f9-4d5d-92e8-e20550e22509 <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/bc650acd-ea4a-4b8b-8dec-25f5a014e5cc | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/4):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23a9d-7aad-7126-b0da-31f2f39d9e7e, reclaim events 1
12.1 | A | OBSERVED-INVALID | run success: A-1 not established: repairs [01a23a9d-97b2-70eb-8843-2a21fc6ec427] || run timeout: A-1 not established: repairs [01a23a9e-145f-7347-baa6-d843088b9b44]
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established
F-O | paths | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: new row for relation "file_operation" violates check constraint "file_operation_check1"
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 3852, blocked by {1660}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {2020}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {1236}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-INVALID | EDT first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true || CAS first: NOT ESTABLISHED; EDT COMMITTED; CAS abandoned=0 examined=1 failed=0; final state RECEIVING; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "physical_location_owner" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 7408 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql

```

**Builder's classification (sd-20261203-08, commit `1201929`; scope Proof 1, 12.1, F-O; the same on all four cells).**
- *Substantive observation (GAS-GB-PREP-010, new):* with the accepted Flyway configuration (Flyway 12.4.0, PostgreSQL
  transactional lock on by default, so `useSingleConnection()` is false), a migration's own transaction and its
  `flyway_schema_history` row commit **separately**. Held at the history row's COMMIT, the V9002 control migration's
  `installation_state` and SEED receipt were already visible to a fresh read; terminating the held backend left them
  committed without a history row, so the §7.4 SEED classification refused (all-or-none not met), and in Proof 1 (e) the
  history said "not committed" for V9005 while its table existed, so the rerun failed ("relation already exists"). This
  bears on contract §7.1 E-5, §7.4 (Flyway branch) and §9.2 SEED atomicity. Not corrected (owner decision).
- *Harness defects (fixed after this run):* the COMMIT barrier was not installed on the receipt table for ENTER_OFFLINE,
  REBIND and READY, so those in-doubt runs never reached it (Proof 1 (f), (j), (o) INVALID); two commands written
  back-to-back to one subject overwrote each other (12.1 A and C INVALID); the BLOCKED fixture lacked its
  `blocked_reason` (F-O paths); harness fixture sessions lacked the `gas` search path the accepted trigger functions
  rely on (F-O late); the stale-CAS fixture aged the lease but not `last_progress_at` (F-O stale-cas).
- *Observed as expected:* Proof 1 (c), (d), (i), (l), (m), (n); the bootstrap path and the ARCHIVE_INITIALIZED in-doubt
  runs of (h) and (o) (both outcomes); 12.1 B; F-O opposite and renewal.

## sd-20261203-09 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE
Workflow run `47052469299` (Gate B feasibility (guarded)), commit `682fc0ca57e284eaf3d441db805de36b2fa3abf9`, created 2026-12-03T06:45:21Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261203-09 invoked by head commit 682fc0ca57e284eaf3d441db805de36b2fa3abf9
```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (5/5):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [7a846549-72f1-450e-9ef8-2cfed56fc202 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23aab-a7e2-7dda-9d4b-e2a6e58a4be7, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=8721; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23aab-c4a2-7185-b901-e786b1dc34ac / HELD interval=01a23aab-c50f-7603-b2a3-da233892caf7; A-5 R acquired [01a23aab-b081-7a28-b372-8ef39c39f8b5]; A-6 blockers {8721}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=8908; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23aab-e282-7c81-846f-cbbca4ecc28a / HELD interval=01a23aab-e2f2-79c2-92ae-db3cb3d7baaf; A-5 R acquired [01a23aab-ce8c-72ae-a215-278d4de6437f]; A-6 blockers {8908}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,17) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (4/5):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 49b23e7b-0ca4-4a1b-b82d-ca8dcd2f6086; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/49b23e7b-0ca4-4a1b-b82d-ca8dcd2f6086 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 543dc020-6030-46cf-a43d-64939a1df124; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/543dc020-6030-46cf-a43d-64939a1df124 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 03f7f84b-b5c6-47b8-9cf9-bae2c4386fdd; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/03f7f84b-b5c6-47b8-9cf9-bae2c4386fdd X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/638b78c6-cb44-40a2-9f21-0bf0d3db9467 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/cecd6174-5d2a-457c-ae43-9fbb38169380/gateb-host-11981f088b], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/cecd6174-5d2a-457c-ae43-9fbb38169380/gateb-host-11981f088b; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/027d3078-6a8f-457c-987f-f335ad9dc17e/gateb-host-b79ab204d3], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/027d3078-6a8f-457c-987f-f335ad9dc17e/gateb-host-b79ab204d3; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/5):

```
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/02ac299f-5191-47a7-a118-8ec828502992 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/ea1d0518-dc23-43a2-8ad5-d8707a696dc4 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/5):

```
Proof 2 | (m) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (p) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: permission denied for view pg_stat_activity at ScratchWorld.record:441 at ScratchWorld.connect:415 at Proof2Extra.caseP:634 at ItemRunner.guarded:33
Proof 2 | (g) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.genealogyarchive.service.RuleViolationException: Files cannot be uploaded right now: Storage Volume 01a23aaa-f3d9-7e12-9e0d-3d4249d68868 cannot be used: this installation has no root configured for it at Proof2Runner.received:171 at Proof2Extra.caseG:214 at ItemRunner.guarded:33 at Proof2Runner.run:92
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.caseF:724 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-O | paths | OBSERVED-INCONCLUSIVE | 14 EDTs; prefix-first/order violations 0; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=24, EDT with O prefix (1 row)=9, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=5, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]; cancel performed=true state=CANCELLED; U release no U record
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 5308, blocked by {5297}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {5351}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {5447}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 5607 blocked by {5581}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 5687); EDT backend 5661 blocked by {5687}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5799 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/5):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [6762] terminated by the admin role; W2: process lockHeld=true refusal=01a23aaa-1c2a-7693-af50-475c4879b8df:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23aaa-2cb5-7e95-87a6-113bbabd73cc:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23aaa-31d7-7c4b-acd5-c48bb6fd2ef7:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23aaa-31d7-7c4b-acd5-c48bb6fd2ef7:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23aaa-542d-70fc-a4ed-a016c979496b:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23aaa-6871-7c49-99e6-2f0765c3a7b9:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=7072,_backendStart=2026-12-03_06:49:36.220641+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [7072] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.genealogyarchive.service.RuleViolationException: Files cannot be uploaded right now: Storage Volume 01a23aaa-bcf2-7849-82d3-ea2c06c45d54 cannot be used: this installation has no root configured for it at Proof2Runner.received:171 at Proof2Extra.caseB:127 at ItemRunner.guarded:33 at Proof2Runner.run:87
Proof 2 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}

```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (5/5):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [eb1aee5d-f506-44ff-9aaa-d3243d9d96eb (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23aab-ab3a-779f-879b-5b697ac5e00f, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=7020; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23aab-cbae-7007-be8a-bb6f9e6cceff / HELD interval=01a23aab-cc1c-7d76-8935-43d4f5ca359d; A-5 R acquired [01a23aab-b7a0-7bc8-9233-88aac1fa6839]; A-6 blockers {7020}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=7207; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23aab-e954-7da3-b21d-1d5293fad6e8 / HELD interval=01a23aab-e9c4-7e5e-b23a-25057048f8a4; A-5 R acquired [01a23aab-d55d-768e-b340-79d8bb607502]; A-6 blockers {7207}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,16) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/5):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt bbef0655-6c5f-4c8e-88f3-3dbdaadfff02; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/bbef0655-6c5f-4c8e-88f3-3dbdaadfff02 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt a300e9a3-aa11-431d-b05c-6d03b7c06307; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/a300e9a3-aa11-431d-b05c-6d03b7c06307 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt bc037f52-3c9c-455d-9e6e-a3ad81cdc90e; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/bc037f52-3c9c-455d-9e6e-a3ad81cdc90e X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/94fea4fb-76d0-4ef8-9c99-1cc0d0108304 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/4c127924-1d4e-4df3-955d-88e186aa0fc4/gateb-host-3f369a4f67], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/4c127924-1d4e-4df3-955d-88e186aa0fc4/gateb-host-3f369a4f67; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/1749e68b-2880-47a0-b685-05f002819917/gateb-host-a79abb98c5], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/1749e68b-2880-47a0-b685-05f002819917/gateb-host-a79abb98c5; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/5):

```
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/e85918b6-ee22-4ec1-ba4c-612b70f15091 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/6e982e8d-ae6b-4a5d-9644-9d6697cfc0f6 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/5):

```
Proof 2 | (m) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (p) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: permission denied for view pg_stat_activity at ScratchWorld.record:441 at ScratchWorld.connect:415 at Proof2Extra.caseP:634 at ItemRunner.guarded:33
Proof 2 | (g) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.genealogyarchive.service.RuleViolationException: Files cannot be uploaded right now: Storage Volume 01a23aaa-fa24-7dc2-913b-97252965294e cannot be used: this installation has no root configured for it at Proof2Runner.received:171 at Proof2Extra.caseG:214 at ItemRunner.guarded:33 at Proof2Runner.run:92
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.caseF:724 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-O | paths | OBSERVED-INCONCLUSIVE | 14 EDTs; prefix-first/order violations 0; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=24, EDT with O prefix (1 row)=9, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=5, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]; cancel performed=true state=CANCELLED; U release no U record
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 3594, blocked by {3583}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {3637}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {3734}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 3898 blocked by {3872}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 3978); EDT backend 3952 blocked by {3978}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 4090 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/5):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5062] terminated by the admin role; W2: process lockHeld=true refusal=01a23aaa-2976-7894-bf24-46f098466904:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23aaa-387a-76a4-95c7-effe836aeffe:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23aaa-3cef-7e20-8dc0-0d862f3b669d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23aaa-3cef-7e20-8dc0-0d862f3b669d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23aaa-5ea6-7d72-8142-8b58b6003762:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23aaa-7237-705d-8e6e-770b4d86f141:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=5375,_backendStart=2026-12-03_06:49:38.77419+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [5375] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.genealogyarchive.service.RuleViolationException: Files cannot be uploaded right now: Storage Volume 01a23aaa-c4c1-712e-820a-00cfff005d47 cannot be used: this installation has no root configured for it at Proof2Runner.received:171 at Proof2Extra.caseB:127 at ItemRunner.guarded:33 at Proof2Runner.run:87
Proof 2 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}

```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (5/5):

```
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23ab4-bfeb-79a2-802a-c904daeea221:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=9144,_backendStart=2026-12-03_07:00:54.105005+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [9144] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INCONCLUSIVE | OD-R5: no Windows real-kernel stall method; LABELLED JAVA-SEAM TEST, the real-kernel claim is not credited. Java-seam observation: W2 attempts while W1 was blocked 4, without effect true; W1 then COMPLETED
Proof 2 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}
Proof 2 | (m) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (p) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: permission denied for view pg_stat_activity at ScratchWorld.record:441 at ScratchWorld.connect:415 at Proof2Extra.caseP:634 at ItemRunner.guarded:33
Proof 2 | (g) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.javaSeamStall:170 at Proof2Extra.caseG:203 at ItemRunner.guarded:33
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.caseF:724 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/5):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [c0fbc582-f566-48b1-97f2-ecec7d8fd772 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [2200] terminated by the admin role; W2: process lockHeld=true refusal=01a23ab4-4847-7bae-b5bb-3e0553540408:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23ab4-6868-7e58-be27-0e73adaf1be4:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23ab4-7200-77a2-be81-26c92a1ebd08:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23ab4-7200-77a2-be81-26c92a1ebd08:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23ab4-a5d4-79b7-bf70-4b38046a5899:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/5):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 2e8d90cd-ce8a-4f10-9570-52167bfd6d1a; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/2e8d90cd-ce8a-4f10-9570-52167bfd6d1a X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt bcaf18d6-07ff-45bb-858c-b4617b24aa69; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/bcaf18d6-07ff-45bb-858c-b4617b24aa69 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt bf546c51-4f3a-422c-889f-5b19d66f4b49; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/bf546c51-4f3a-422c-889f-5b19d66f4b49 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/7ccbad33-c40e-41a7-b9f9-d46d7f40f341 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/0aac3402-32d1-49aa-839a-17ec6c32f42a/gateb-host-ba01378421], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/0aac3402-32d1-49aa-839a-17ec6c32f42a/gateb-host-ba01378421; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/dd84f3ea-3db9-48d8-bc3b-6b468de68e02/gateb-host-3edea72679], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/dd84f3ea-3db9-48d8-bc3b-6b468de68e02/gateb-host-3edea72679; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/5):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/d4e4e3a7-782b-4014-9f23-653b13ff304c — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/dbc92bbb-7172-4770-b847-3cbd0098192e | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ab7-fbc6-7aaa-860a-7193cf17f998, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=2204; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ab8-2c10-707c-860d-55046ab3a916 / HELD interval=01a23ab8-2c93-7ff6-8f92-6bc2d361cc45; A-5 R acquired [01a23ab8-15ff-7058-8d70-475b42a98591]; A-6 blockers {2204}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=5104; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ab8-5f78-7d85-8eea-822b895cc719 / HELD interval=01a23ab8-601e-7700-87cd-5198c1163eae; A-5 R acquired [01a23ab8-494d-78cc-b4d0-b5acbdef903d]; A-6 blockers {5104}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,17) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established
F-O | paths | OBSERVED-INCONCLUSIVE | 14 EDTs; prefix-first/order violations 0; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=24, EDT with O prefix (1 row)=9, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=5, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]; cancel performed=true state=CANCELLED; U release no U record
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 3472, blocked by {4292}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {2740}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {8136}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 8688 blocked by {6848}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 7616); EDT backend 1912 blocked by {7616}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 7844 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true

```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (5/5):

```
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23ab5-5948-7a4c-b7c5-6c48b2e674bd:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=8176,_backendStart=2026-12-03_07:01:33.348226+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [8176] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INCONCLUSIVE | OD-R5: no Windows real-kernel stall method; LABELLED JAVA-SEAM TEST, the real-kernel claim is not credited. Java-seam observation: W2 attempts while W1 was blocked 4, without effect true; W1 then COMPLETED
Proof 2 | (e) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}
Proof 2 | (m) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (p) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: permission denied for view pg_stat_activity at ScratchWorld.record:441 at ScratchWorld.connect:415 at Proof2Extra.caseP:634 at ItemRunner.guarded:33
Proof 2 | (g) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.javaSeamStall:170 at Proof2Extra.caseG:203 at ItemRunner.guarded:33
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.lang.IllegalStateException: receive did not stage: receive ERROR org.springframework.jdbc.BadSqlGrammarException: PreparedStatementCallback; bad SQL grammar [SELECT pg_backend_pid() AS pid, (SELECT backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()) AS bs ] at Proof2Runner.received:171 at Proof2Extra.caseF:724 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/5):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [0c33ae8d-313c-4c6f-82fe-aa4c0a198c67 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (a) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (b) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (g) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | (k) | OBSERVED-NOT_RUN | runner not implemented
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [5004] terminated by the admin role; W2: process lockHeld=true refusal=01a23ab4-e0ad-7bd3-a6a4-ae090f1f45c8:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23ab5-029d-7785-93d7-f8771198230b:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23ab5-0cbc-7894-82ef-9bf513e241bd:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23ab5-0cbc-7894-82ef-9bf513e241bd:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23ab5-3e84-7759-957c-e14b8ff5caa5:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/5):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 5bbe6abb-d228-4ba7-9aa6-1198813551f0; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/5bbe6abb-d228-4ba7-9aa6-1198813551f0 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt eba2c6c4-a1de-4b1a-84d1-ea1e371940c1; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/eba2c6c4-a1de-4b1a-84d1-ea1e371940c1 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt b516e821-7dac-40de-9241-445f05bf65d7; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/b516e821-7dac-40de-9241-445f05bf65d7 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/eed71226-2edd-4280-b6cc-7f3dd40ac2fe X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/fa561485-9f38-4e60-b548-e0b825c68db6/gateb-host-213d7a641e], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/fa561485-9f38-4e60-b548-e0b825c68db6/gateb-host-213d7a641e; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/b4e94ff9-4470-43ea-a24c-54bd0030f5d8/gateb-host-41d418ad59], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/b4e94ff9-4470-43ea-a24c-54bd0030f5d8/gateb-host-41d418ad59; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/5):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-INVALID | harness defect: case aborted: gateb.maint.MaintenanceTool$Refused: X-2 refused: CAS matched 0 rows at MaintenanceTool.lambda$x2Ready$5:304 at MaintenanceTool.transaction:815 at MaintenanceTool.x2Ready:298 at Proof1Recovery.exit:177
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/5f309f3d-404f-4381-a7a1-27b0872e7865 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/1cc9578f-0d75-4bc0-be66-81b9a6b17a76 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/5):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ab8-81c6-7508-8f62-b18882349e4a, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=6884; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ab8-b2e0-7f2c-a8bc-90cf401cd626 / HELD interval=01a23ab8-b39b-791f-9e2f-6f8ab535856e; A-5 R acquired [01a23ab8-9bf8-77ed-8741-bbe88a131125]; A-6 blockers {6884}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=8476; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ab8-e61f-70ca-a609-888bad6e99aa / HELD interval=01a23ab8-e6db-7024-b863-8d028df3cf2f; A-5 R acquired [01a23ab8-cfa7-73da-9c75-da2a6751d60a]; A-6 blockers {8476}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,16) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-INVALID | the two RECEIVING operations were not established
F-O | paths | OBSERVED-INCONCLUSIVE | 14 EDTs; prefix-first/order violations 0; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=24, EDT with O prefix (1 row)=9, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=5, single-row receiver renewal (terminal)=2}; paths not exercised: [U release]; cancel performed=true state=CANCELLED; U release no U record
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 2800, blocked by {2184}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {3600}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {496}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 1108 blocked by {8080}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 6056); EDT backend 5556 blocked by {6056}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-INVALID | harness defect: case aborted: org.postgresql.util.PSQLException: ERROR: relation "gas.quarantine" does not exist
Proof 1 | (c) | OBSERVED-PASS | orphan backend 9540 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true

```

**Builder's classification (sd-20261203-09, commit `682fc0c`; scope Proof 1, Proof 2, 12.1, F-O; identical on all four cells).**
- *Substantive observation (GAS-GB-PREP-010), confirmed:* Proof 1 (e) terminate branch — the history said V9005 was not
  committed while its table existed ("migration effect at the decision: 1 gateb_p1e_step3 tables"), so the rerun failed;
  Proof 1 (h)/(o) SEED terminate branch refused for the same reason. The decision itself was never taken while the
  attempting backend lived (UNDECIDED in every branch).
- *Observed as expected:* Proof 1 (c), (d), (i), (j) (READY in doubt, both outcomes), (l), (m), (n); 12.1 A (success and
  timeout runs) and B; F-O opposite, renewal, stale-cas (both orders); Proof 2 (a), (c), (h), (i), (j), (k), (l) (zero
  40P01 across 25 rounds), (n) (label missing, changed, truncated), (o), (q). Windows Proof 2 (b): labelled Java seam,
  INCONCLUSIVE by OD-R5.
- *Harness defects (fixed after this run):* the REBIND retry continued with a tool configured for the old binding (Proof 1
  (f), (o) aborted at X-2); the Proof 2 writer helper overwrote caller-supplied volume keys, so the stall-volume writers
  had no root for their volume (Proof 2 (b) Linux, (g)); (p) revoked the census before its try/finally, which left it
  revoked for later cases ((f) aborted) and its own probe used a recording connection that reads the census; the
  quarantine table is `quarantine_object` (Proof 2 (d), (e), (m), F-O late); the cancellation in F-O paths moved the
  partial copy (CANCELLED_COPY), so no unresolved record and no U release arose — the UNVERIFIED branch now gets a
  foreign object at the planned target (fixture). 12.1 C: the two receiving operations were not established; cause not
  visible in the annotation (diagnostics added).

## sd-20261203-10 — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE
Workflow run `47056132940` (Gate B feasibility (guarded)), commit `229b7d4663d2cb8d181a9859de2a5fdc03f0e21b`, created 2026-12-03T07:13:10Z, conclusion **success**.

### Shakedown guard (D4-38; non-evidentiary): success
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE:

```
shakedown sd-20261203-10 invoked by head commit 229b7d4663d2cb8d181a9859de2a5fdc03f0e21b
```

### Shakedown / W18 (NOT GATE B EVIDENCE): success
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18:

```
1 further annotation(s) not shown; see the artifact
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (9/10):

```
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23adb-6e19-7f8a-842e-259cf76d844d:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23adb-75c8-7f65-ac68-cd5365d5c14d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23adb-75c8-7f65-ac68-cd5365d5c14d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23adb-a06d-72be-8296-b15814844ff9:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23adb-b8cb-798e-8e95-d218c7795fd6:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=1500,_backendStart=2026-12-03_07:43:28.154403+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [1500] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INCONCLUSIVE | OD-R5: no Windows real-kernel stall method; LABELLED JAVA-SEAM TEST, the real-kernel claim is not credited. Java-seam observation: W2 attempts while W1 was blocked 4, without effect true; W1 then COMPLETED
Proof 2 | (e) | OBSERVED-FAIL | renewal loss with a live receiver -> ABANDONED, staging kept while the receiver may write, then the receiver's own cleanup (e1) or recovery's after its confirmed exit (e2); no STAGED and no File; actively renewing slow upload unchanged (e3); FAILURES: [e3: an actively renewing slow upload changed: RECEIVING / receive-hold op=01a23adc-4fe6-7024-8546-6e8a6e803cfd state=ABANDONED]
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}
Proof 2 | (m) | OBSERVED-FAIL | branches (requested->reached) [UNVERIFIED->UNVERIFIED, ABSENT->ABSENT, CANCELLED_COPY->CANCELLED_COPY]; each refused with no Q/U/claim/staging change while the live owner held the interval (its advisory backend terminated), then finalized after its confirmed exit with every O-writing step an EDT; FAILURES: [UNVERIFIED: finalization perform-cancel performed=true state=CANCELLED, violations [conn 13 (cmd-2): prefix not in ascending uuid order: [01a23add-a406-723f-8d6e-a685ca64d6f2, 01a23add-a406-723f-8d6e-a685ca64d6f2]], unclassified 0]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (8/10):

```
Proof 1 | (k) | OBSERVED-PASS | phase3-accepted and phase4-legacy builds, 7 commands each, with the old configuration and the retired (rotated) credential, and with the new supported configuration: database mutation none true; protected filesystem effect none true; per command: {genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential status=exit 3: ...vailable: PSQLException: FATAL: password authentication failed for user "gateb_legacy_117f8c18" Ready : NO 07:38:26.770 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown initiated... 07:38:26.873 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown completed., genealogy-archive-phase3-accepted-c494d6a.jar new-config status=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential migrate=exit 3: ...ri.HikariDataSource -- gas-migrate - Start completed. 07:38:38.010 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown initiated... 07:38:38.604 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown completed. Database problem: Failed to obtain JDBC Connection, genealogy-archive-phase3-accepted-c494d6a.jar new-config migrate=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential init-volume=exit 3: ...n failed  [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-INVALID | legacy installation not established: {init-archive=exit 0: ...do not copy this database to start an unrelated archive (that would duplicate the Archive ID). 07:42:54.511 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown initiated... 07:42:54.515 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown completed., create-admin=exit 0: ...sfully validated 26 migrations (execution time 00:00.020s) Administrator 'gatebadmin' created. 07:42:56.346 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown initiated... 07:42:56.350 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown completed., register-volume=exit 0: ...163f2ac9 Add it to storageRoots in the installation configuration, then run init-volume. 07:42:57.923 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown initiated... 07:42:57.940 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown completed.}
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [6932] terminated by the admin role; W2: process lockHeld=true refusal=01a23adb-5440-7a97-8f4b-8e90189abac4:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (7/10):

```
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/fbf0b4b2-79b5-48ca-9951-2ff12ac8dd95 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/8e534bf7-7318-4eba-8b35-d4774073e1a2 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: fresh read while alive [READY/3e9f6cef-699e-408c-8ff8-2b1d753dcdf9], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read AFTER_M3; receipts of the kind for the in-doubt attempt 0 (all attempts 1); final R [truncated; full text in the artifact]
Proof 1 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject P1b did not answer 'reclaim-hold 01a23ad4-a573-7afb-a84f-6c223ec305db' within PT2M at Launcher.command:215 at Proof1Services.caseB:265 at ItemRunner.guarded:33 at Proof1Services.run:82
Proof 1 | (g) | OBSERVED-FAIL | service gateb-p1g30da47 with a restart policy: NEGATIVE CONTROL (restart policy left enabled; producer killed, manager restarted it as pid 9432): entry M-4 refused: producer service(s) able to run or restart: [gateb-p1g30da47 start=auto failureActions=[restart/2000] state=STOPPED]; SUPPORTED PATH: frozen at M-2, entry M-4 refused: a compatible producer holds the fence, X-3 (d) restored not reached; configuration before WINDOWS|gateb-p1g30da47|failureflag=0|start=auto|reset=3600|actions=restart/2000|running=RUNNING / after ; started again (X-4 analogue) pid 0

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (6/10):

```
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/06e07770-8774-4487-a9b7-8590447a6128/gateb-host-7d3540b7fa], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/06e07770-8774-4487-a9b7-8590447a6128/gateb-host-7d3540b7fa; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/e86e1c64-46fe-48db-b398-8dc83574560c/gateb-host-17af4aa8a0], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/e86e1c64-46fe-48db-b398-8dc83574560c/gateb-host-17af4aa8a0; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [58fdf843-94fa-4018-b9e9-69f701ea3a1f (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (5/10):

```
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/5d573386-a9b1-415e-b1d3-92d51c15e546 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/1b5d0e9e-0ce9-46b2-8b92-6366d50eea0a | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 1842f42f-43d7-40c0-ad98-fb68156df297; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/1842f42f-43d7-40c0-ad98-fb68156df297 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt fd60c078-26f6-4cab-bce6-9f821c0611ea; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/fd60c078-26f6-4cab-bce6-9f821c0611ea X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 6f66b486-73c3-4298-895a-6cfe211ae231; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/6f66b486-73c3-4298-895a-6cfe211ae231 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/636804f2-3dcb-45b0-af55-4e60c13fc6d9 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (4/10):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-PASS | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY :: REBIND/terminate: fresh read while alive [OFFLINE/23ed496f-7e25-45ba-a29d-45feecfcab69/gateb-host-75d32b6a82], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/e44bc0eb-6f28-42e5-8325-d7099ac74fe4/gateb-host-75d32b6a82-rebound; every READY digest from a validation report true | REBIND/release: fresh read while alive [OFFLINE/7e57bc11-2e88-4aa4-b5f3-750e856115ab/gateb-host-85c34bf523], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/12dbe0bf-236b-479a-bf52-9160b1ceb898/gateb-host-85c34bf523-rebound; every READY digest from a validation report true | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-e6c9518341-rebound (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (3/10):

```
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-3{pid=5736, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=4404, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: SCM wrapper pid 5724 alive; its children [] no longer include 4404 (CIM parent enumeration); OS enumeration: pid absent], normal-exit={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM wrapper pid 5768 alive; its children [] no longer include 6856 (CIM parent enumeration); OS enumeration: pid absent, afterAllExited=ACQUIRED}}
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-03T07:30:28.961691800Z DONE gc gc pressure applied, 7409272 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-dd0e4852\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-dd0e4852\filelink-12\fence, C:\gateb-work-dd0e4852\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5620 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (2/10):

```
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_3048); live -> ABSENT (no_process_with_pid_3048), Worker observes Web: dead -> ABSENT (no_process_with_pid_7640); live -> ABSENT (no_process_with_pid_7640), administrator observes Worker: dead -> ABSENT (no_process_with_pid_8764); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_9576); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-03T07:25:27.308Z -> canonical 2026-12-03T07:25:27.308Z -> timestamptz 2026-12-03T07:25:27.308Z exact; OS source Win32_Process.CreationDate raw 134407563273082930 (derived 2026-12-03T07:25:27.308293Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (9 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT, sample 3 classified the live process ABSENT, sample 4 classified the live process ABSENT, sample 5 classified the live process ABSENT, sample 6 classified the live process ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT, t+3: ABSENT start=no-handle, t+4: ABSENT start=no-handle, t+5: ABSENT start=no-handle, t+6: ABSENT start=no-handle]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 7960: recorded (dead) process classified DIFFERENT
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=7908, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=9584, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [17, 15] ms; launches took 14634 ms); OS view: java.exe           pid: 7908   type: File           48C: C:\gateb-fence-dd0e4852\fence-1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W18 (1/10):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ae1-ed15-7d21-b70f-a5836f04512e, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=1784; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ae2-17df-712a-8eb9-110bbf422dcf / HELD interval=01a23ae2-186a-74ba-892a-5ca9f1017acf; A-5 R acquired [01a23ae2-01a2-75f5-94cf-41936a72c727]; A-6 blockers {1784}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=6776; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ae2-430d-757d-bea7-bb863593edeb / HELD interval=01a23ae2-43a9-7969-b18a-3c41a0760542; A-5 R acquired [01a23ae2-2d44-702b-b756-db2eed158ac5]; A-6 blockers {6776}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,17) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-PASS | CHARACTERISATION ONLY (never validation): B locked before A (instrumentation [01a23ae2-6068-742b-8060-7d3575a9477e] at B's barrier); prefix A held, then waited on B (blocked by {1804}, multi-row backend 1804); after the barrier: multi-row updated 2, prefix sqlstate=40P01 ERROR: deadlock detected
F-O | paths | OBSERVED-FAIL | 13 EDTs; prefix-first/order violations 1 [conn 73 (cmd-4): prefix not in ascending uuid order: [01a23ad1-f0b3-7105-a41b-ee456daf09e3, 01a23ad1-f0b3-7105-a41b-ee456daf09e3]]; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=26, EDT with O prefix (1 row)=7, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=6, single-row receiver renewal (terminal)=2}; paths not exercised: none; cancel performed=true state=CANCELLED; U release resolution=NOT_ARCHIVAL open=false
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 3576, blocked by {9584}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {5328}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {5900}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 1376 blocked by {8376}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 8976); EDT backend 5992 blocked by {8976}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-PASS | late claimant 81e0ff8a-350d-48a6-82ad-70fb19dad4dd after discovery: settlement EDT rolled back with only its prefix and the unlocked re-read true (1 such transaction(s)); rediscovered settlement committed with the claimant in its prefix true; its claim released true; quarantine QUARANTINED; W2 lockHeld=true refusal=none state=COMPLETED null; violations 0

```

### Shakedown / L18 (NOT GATE B EVIDENCE): success
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18:

```
1 further annotation(s) not shown; see the artifact
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (9/10):

```
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-4{pid=6130, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=6149, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, lastExit=parent exit 137; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=6250, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent, exit-normal-exit-3-10{pid=6269, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent], normal-exit={afterAllExited=ACQUIRED, lastExit=parent exit 0; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}}
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-03T07:18:44.160706941Z DONE gc gc pressure applied, 6949232 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: RELEASE OBSERVED after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: ACQUIRED). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-5de0706b/filelink-12/fence=REFUSED symbolic link in path: /tmp/gateb-work-5de0706b/filelink-12/fence, /tmp/gateb-work-5de0706b/dirlink-12/fence-12=REFUSED symbolic link in path: /tmp/gateb-work-5de0706b/dirlink-12}
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ad3-17c5-769f-82e8-c5d87cb486d5, reclaim events 1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (8/10):

```
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_5247); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_5307); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_5366); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-03T07:15:24.540Z -> canonical 2026-12-03T07:15:24.540Z -> timestamptz 2026-12-03T07:15:24.540Z exact; OS source /proc/5424/stat field 22 raw 15554 (derived 2026-12-03T07:15:24.540Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-03T07:15:24.980Z, t+1: SAME start=2026-12-03T07:15:24.980Z, t+2: SAME start=2026-12-03T07:15:24.980Z, after +90 s step: DIFFERENT start=2026-12-03T07:16:54.980Z, after stepping back: SAME, t+3: SAME start=2026-12-03T07:15:24.980Z, t+4: SAME start=2026-12-03T07:15:24.980Z, t+5: SAME start=2026-12-03T07:15:24.980Z, t+6: SAME start=2026-12-03T07:15:24.980Z, t+7: SAME start=2026-12-03T07:15:24.980Z, t+8: SAME start=2026-12-03T07:15:24.980Z, t+9: SAME start=2026-12-03T07:15:24.980Z, t+10: SAME start=2026-12-03T07:15:24.980Z, t+11: SAME start=2026-12-03T07:15:24.980Z, t+12: SAME start=2026-12-03T07:15:24.980Z, t+13: SAME start=2026-12-03T07:15:24.980Z, t+14: SAME start=2026-12-03T07:15:24.980Z, t+15: SAME start=2026-12-03T07:15:24.980Z, t+16: SAME start=2026-12-03T07:15:24.980Z, t+17: SAME start=2026-12-03T07:15:24.980Z, t+18: SAME start=2026-12-03T07:15:24.980Z, t+19: SAME start=2026-12-03T07:15:24.980Z]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 5965: recorded (dead) process classified DIFFERENT
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=6025, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=6044, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=6064, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held at once; each holder's own wait from start to lock [16, 13, 13] ms; launches took 316 ms); OS view: inode 4734825: 14: POSIX  ADVISORY  READ 6044 08:01:4734825 0 EOF | 18: POSIX  ADVISORY  READ 6064 08:01:4734825 0 EOF | 22: POSIX  ADVISORY  READ 6025 08:01:4734825 0 EOF | 

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (7/10):

```
Proof 1 | (g) | OBSERVED-FAIL | service gateb-p1g-cf1246.service with a restart policy: NEGATIVE CONTROL (restart policy left enabled; producer killed, manager restarted it as pid 8988): entry M-4 refused: producer service(s) able to run or restart: [gateb-p1g-cf1246.service UnitFileState=enabled ActiveState=activating Restart=on-failure]; SUPPORTED PATH: frozen at M-2, entry ERROR java.io.IOException: sudo -n systemctl mask gateb-p1g-cf1246.service exited 1: Failed to mask unit: File /etc/systemd/system/gateb-p1g-cf1246.service already exists. at ServiceFreeze.exec:221 at ServiceFreeze.freeze:113 at MaintenanceTool.m2Freeze:200 at Proof1Services.tryEntry:134, X-3 (d) restored not reached; configuration before SYSTEMD|gateb-p1g-cf1246.service|Restart=on-failure|UnitFileState=enabled|actions=|running=active / after ; started again (X-4 analogue) pid 0
Proof 1 | (k) | OBSERVED-PASS | phase3-accepted and phase4-legacy builds, 7 commands each, with the old configuration and the retired (rotated) credential, and with the new supported configuration: database mutation none true; protected filesystem effect none true; per command: {genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential status=exit 3: ...vailable: PSQLException: FATAL: password authentication failed for user "gateb_legacy_8c655d9d" Ready : NO 07:23:04.555 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown initiated... 07:23:04.561 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown completed., genealogy-archive-phase3-accepted-c494d6a.jar new-config status=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential migrate=exit 3: ...ri.HikariDataSource -- gas-migrate - Start completed. 07:23:15.696 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown initiated... 07:23:16.072 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown completed. Database problem: Failed to obtain JDBC Connection, genealogy-archive-phase3-accepted-c494d6a.jar new-config migrate=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential init-volume=exit 3: ...n failed  [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-INVALID | legacy installation not established: {init-archive=exit 0: ...do not copy this database to start an unrelated archive (that would duplicate the Archive ID). 07:28:03.742 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown initiated... 07:28:03.750 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown completed., create-admin=exit 0: ...sfully validated 26 migrations (execution time 00:00.020s) Administrator 'gatebadmin' created. 07:28:05.580 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown initiated... 07:28:05.591 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown completed., register-volume=exit 0: ...7ce556cc Add it to storageRoots in the installation configuration, then run init-volume. 07:28:07.118 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown initiated... 07:28:07.129 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown completed.}

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (6/10):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [55004f1e-08ed-4eca-acf9-b1fcc9740c18 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/79e0b9f2-2ab1-43d5-8342-31fe89e0a656 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/0930582f-96de-43d0-b432-b2ac8a151e0c | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: fresh read while alive [READY/f90219c8-208f-4664-a5ff-96a8e4c794fa], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read AFTER_M3; receipts of the kind for the in-doubt attempt 0 (all attempts 1); final R [truncated; full text in the artifact]
Proof 1 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject P1b did not answer 'reclaim-hold 01a23ac6-f912-76a4-9cb0-8a0da3763633' within PT2M at Launcher.command:215 at Proof1Services.caseB:265 at ItemRunner.guarded:33 at Proof1Services.run:82

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (5/10):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt fa665a3b-032d-469f-824f-b81f3885ec7b; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/fa665a3b-032d-469f-824f-b81f3885ec7b X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 4b79daf8-ead1-4938-8a65-22055dca474b; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/4b79daf8-ead1-4938-8a65-22055dca474b X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 7cb33b2c-e03b-481d-b603-f27a3c395f30; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/7cb33b2c-e03b-481d-b603-f27a3c395f30 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/fba90ff6-8434-47de-9ec0-d57e63fd7dc5 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/48d205df-45c6-4419-ad4d-4d095ec80ca3/gateb-host-ca3beda39b], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/48d205df-45c6-4419-ad4d-4d095ec80ca3/gateb-host-ca3beda39b; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/2870e3eb-9596-49af-a652-1795fdec0ca9/gateb-host-6a64e7a888], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/2870e3eb-9596-49af-a652-1795fdec0ca9/gateb-host-6a64e7a888; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (4/10):

```
Proof 1 | (f) | OBSERVED-PASS | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY :: REBIND/terminate: fresh read while alive [OFFLINE/cbbd6fd6-a915-4b0b-a081-441348fa89c7/gateb-host-a023f3a7a5], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/a7d0ac80-6808-470b-a2d9-269692273cd7/gateb-host-a023f3a7a5-rebound; every READY digest from a validation report true | REBIND/release: fresh read while alive [OFFLINE/fbbb206f-114f-41d4-a706-9a8e83ed35c3/gateb-host-4bd43ca483], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/772dd152-bf1d-4923-a1c4-1fecd9016086/gateb-host-4bd43ca483-rebound; every READY digest from a validation report true | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-b02d619439-rebound (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/53b7b712-fe2e-4fec-aaef-172a6b7cefb0 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/e5122906-dd59-4883-b0e7-4b62bf7e611a | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (3/10):

```
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {7179}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {7275}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 7436 blocked by {7410}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 7516); EDT backend 7490 blocked by {7516}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-PASS | late claimant 5cdb0c42-8235-48fd-972e-91929e45b11d after discovery: settlement EDT rolled back with only its prefix and the unlocked re-read true (1 such transaction(s)); rediscovered settlement committed with the claimant in its prefix true; its claim released true; quarantine QUARANTINED; W2 lockHeld=true refusal=none state=COMPLETED null; violations 0
Proof 1 | (c) | OBSERVED-PASS | orphan backend 7632 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (2/10):

```
Proof 2 | (m) | OBSERVED-FAIL | branches (requested->reached) [UNVERIFIED->UNVERIFIED, ABSENT->ABSENT, CANCELLED_COPY->CANCELLED_COPY]; each refused with no Q/U/claim/staging change while the live owner held the interval (its advisory backend terminated), then finalized after its confirmed exit with every O-writing step an EDT; FAILURES: [UNVERIFIED: finalization perform-cancel performed=true state=CANCELLED, violations [conn 13 (cmd-2): prefix not in ascending uuid order: [01a23acf-d9e5-78f4-ad52-926c77cb1ca5, 01a23acf-d9e5-78f4-ad52-926c77cb1ca5]], unclassified 0]
Proof 2 | (p) | OBSERVED-FAIL | pg_stat_activity unreadable by the runtime role (Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for view pg_stat_activity]): while W1 lived W2 process lockHeld=false refusal=none state=PROMOTING null; after W1's confirmed exit PROMOTING with verified bytes false. Rows-hidden variant: not separately constructible (the census is unreadable as a whole here); the reclaim authority never reads it
Proof 2 | (g) | OBSERVED-FAIL | LOCAL KERNEL STALL (device-mapper suspend; NFS reconnection deferred, AU-7): stalled copy and stalled rename, writer killed during each stall; the killed process persisted until the stall ended and the follower acted only after its exit was confirmed; late write-back observed; one verified result each; FAILURES: [g1: Row[state=COMPLETED, interval=null, host=null, pid=0, targetCreated=false, fileId=01a23ad0-51f4-7867-96de-74b7c561c837, message=null] absent exit during stall Optional.empty, g2: Row[state=COMPLETED, interval=null, host=null, pid=0, targetCreated=false, fileId=01a23ad0-811e-788c-ac63-80e4ad1d65cc, message=null] quarantine QUARANTINED]
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject F2o1 did not answer 'reclaim-hold 01a23ad0-8ee9-7be9-8016-e15b5f3ac960' within PT2M at Launcher.command:215 at Proof2Extra.caseF:728 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-PASS | d1 uncommitted acquisition; d2 unknown acquire COMMIT (committed, ended); d3 T-e refused until the administrative role ended the backend; d4 T-f stale EDT rolled back after the reclaim; d5 Q and d6 U EDTs of a dead owner validated by the interval
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-O | paths | OBSERVED-FAIL | 13 EDTs; prefix-first/order violations 1 [conn 73 (cmd-4): prefix not in ascending uuid order: [01a23ac5-4e47-7a15-a462-ce6fbbf65346, 01a23ac5-4e47-7a15-a462-ce6fbbf65346]]; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=26, EDT with O prefix (1 row)=7, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=6, single-row receiver renewal (terminal)=2}; paths not exercised: none; cancel performed=true state=CANCELLED; U release resolution=NOT_ARCHIVAL open=false
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 7138, blocked by {7127}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L18 (1/10):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [10466] terminated by the admin role; W2: process lockHeld=true refusal=01a23acd-b4a4-7bf5-8af4-8eb75d2223e4:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23acd-c556-7bf3-887e-9edfc75953eb:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23acd-caa3-7db1-9745-74e82ad6ca72:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23acd-caa3-7db1-9745-74e82ad6ca72:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23acd-ee04-7397-9a06-73e5220963ee:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23ace-02a6-7faf-a516-ddc0720d51bf:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=10783,_backendStart=2026-12-03_07:28:29.456155+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [10783] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-FAIL | LOCAL KERNEL STALL (device-mapper suspend; not NFS): W1 blocked in the kernel (11019 D percpu_rwsem_wait; ); W2 attempts during the stall 6, all without effect true; W1 after resume COMPLETED, bytes absent
Proof 2 | (e) | OBSERVED-FAIL | renewal loss with a live receiver -> ABANDONED, staging kept while the receiver may write, then the receiver's own cleanup (e1) or recovery's after its confirmed exit (e2); no STAGED and no File; actively renewing slow upload unchanged (e3); FAILURES: [e3: an actively renewing slow upload changed: RECEIVING / receive-hold op=01a23ace-97ef-73a4-a24a-1b608e326149 state=ABANDONED]
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}

```

### Shakedown / L16 (NOT GATE B EVIDENCE): success
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16:

```
1 further annotation(s) not shown; see the artifact
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (9/10):

```
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-4{pid=4274, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent, exit-kill-2-5{pid=4293, account=genealogy-archive, user=genealogy-archive}: parent exit 137; OS enumeration: pid absent], kill={afterAllExited=ACQUIRED, lastExit=parent exit 137; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}, normal-exit-earlierExits=[exit-normal-exit-3-9{pid=4394, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent, exit-normal-exit-3-10{pid=4413, account=genealogy-archive, user=genealogy-archive}: parent exit 0; OS enumeration: pid absent], normal-exit={afterAllExited=ACQUIRED, lastExit=parent exit 0; OS enumeration: pid absent, whileOneLives=REFUSED a compatible producer holds the fence}}
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-03T07:18:15.007219938Z DONE gc gc pressure applied, 6949232 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: RELEASE OBSERVED after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: ACQUIRED). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory symlink refused: {/tmp/gateb-work-8ec40b86/filelink-12/fence=REFUSED symbolic link in path: /tmp/gateb-work-8ec40b86/filelink-12/fence, /tmp/gateb-work-8ec40b86/dirlink-12/fence-12=REFUSED symbolic link in path: /tmp/gateb-work-8ec40b86/dirlink-12}
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ad1-90ab-7456-9c86-96539022ad35, reclaim events 1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (8/10):

```
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
P1 | 1 | OBSERVED-PASS | [service user observes same user: live present=true, service user observes same user: after confirmed exit present=false class=ABSENT, root observes service user: live present=true, root observes service user: after confirmed exit present=false class=ABSENT, service user observes elevated (root): live present=true, service user observes elevated (root): after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-PASS | [service user observes same user: startInstant present, SAME, root observes service user: startInstant present, SAME, service user observes elevated (root): startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-PASS | [service user observes same user: dead -> ABSENT (no_process_with_pid_3418); live -> SAME (start_instants_equal), root observes service user: dead -> ABSENT (no_process_with_pid_3478); live -> SAME (start_instants_equal), service user observes elevated (root): dead -> ABSENT (no_process_with_pid_3537); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-03T07:14:59.350Z -> canonical 2026-12-03T07:14:59.350Z -> timestamptz 2026-12-03T07:14:59.350Z exact; OS source /proc/3595/stat field 22 raw 5535 (derived 2026-12-03T07:14:59.350Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (22 samples) and across a +90 s / -90 s clock step: [after the clock step the live process was classified DIFFERENT]; [t+0: SAME start=2026-12-03T07:14:59.660Z, t+1: SAME start=2026-12-03T07:14:59.660Z, t+2: SAME start=2026-12-03T07:14:59.660Z, after +90 s step: DIFFERENT start=2026-12-03T07:16:29.660Z, after stepping back: SAME, t+3: SAME start=2026-12-03T07:14:59.660Z, t+4: SAME start=2026-12-03T07:14:59.660Z, t+5: SAME start=2026-12-03T07:14:59.660Z, t+6: SAME start=2026-12-03T07:14:59.660Z, t+7: SAME start=2026-12-03T07:14:59.660Z, t+8: SAME start=2026-12-03T07:14:59.660Z, t+9: SAME start=2026-12-03T07:14:59.660Z, t+10: SAME start=2026-12-03T07:14:59.660Z, t+11: SAME start=2026-12-03T07:14:59.660Z, t+12: SAME start=2026-12-03T07:14:59.660Z, t+13: SAME start=2026-12-03T07:14:59.660Z, t+14: SAME start=2026-12-03T07:14:59.660Z, t+15: SAME start=2026-12-03T07:14:59.660Z, t+16: SAME start=2026-12-03T07:14:59.660Z, t+17: SAME start=2026-12-03T07:14:59.660Z, t+18: SAME start=2026-12-03T07:14:59.660Z, t+19: SAME start=2026-12-03T07:14:59.660Z]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 4108: recorded (dead) process classified DIFFERENT
P2 | 1 | OBSERVED-PASS | shared lock from 3 JVMs under [Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive], Account[kind=sudo-user, name=genealogy-archive]]: [holder-1-0{pid=4169, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-1{pid=4189, account=genealogy-archive, user=genealogy-archive} HELD shared=true, holder-1-2{pid=4209, account=genealogy-archive, user=genealogy-archive} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 3 held at once; each holder's own wait from start to lock [8, 8, 8] ms; launches took 313 ms); OS view: inode 4732991: 11: POSIX  ADVISORY  READ 4169 103:01:4732991 0 EOF | 16: POSIX  ADVISORY  READ 4209 103:01:4732991 0 EOF | 17: POSIX  ADVISORY  READ 4189 103:01:4732991 0 EOF | 

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (7/10):

```
Proof 1 | (g) | OBSERVED-FAIL | service gateb-p1g-107f0b.service with a restart policy: NEGATIVE CONTROL (restart policy left enabled; producer killed, manager restarted it as pid 7175): entry M-4 refused: producer service(s) able to run or restart: [gateb-p1g-107f0b.service UnitFileState=enabled ActiveState=activating Restart=on-failure]; SUPPORTED PATH: frozen at M-2, entry ERROR java.io.IOException: sudo -n systemctl mask gateb-p1g-107f0b.service exited 1: Failed to mask unit: File /etc/systemd/system/gateb-p1g-107f0b.service already exists. at ServiceFreeze.exec:221 at ServiceFreeze.freeze:113 at MaintenanceTool.m2Freeze:200 at Proof1Services.tryEntry:134, X-3 (d) restored not reached; configuration before SYSTEMD|gateb-p1g-107f0b.service|Restart=on-failure|UnitFileState=enabled|actions=|running=active / after ; started again (X-4 analogue) pid 0
Proof 1 | (k) | OBSERVED-PASS | phase3-accepted and phase4-legacy builds, 7 commands each, with the old configuration and the retired (rotated) credential, and with the new supported configuration: database mutation none true; protected filesystem effect none true; per command: {genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential status=exit 3: ...vailable: PSQLException: FATAL: password authentication failed for user "gateb_legacy_4102da5e" Ready : NO 07:22:26.622 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown initiated... 07:22:26.713 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown completed., genealogy-archive-phase3-accepted-c494d6a.jar new-config status=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential migrate=exit 3: ...ri.HikariDataSource -- gas-migrate - Start completed. 07:22:37.488 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown initiated... 07:22:37.790 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown completed. Database problem: Failed to obtain JDBC Connection, genealogy-archive-phase3-accepted-c494d6a.jar new-config migrate=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential init-volume=exit 3: ...n failed  [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-INVALID | legacy installation not established: {init-archive=exit 0: ...do not copy this database to start an unrelated archive (that would duplicate the Archive ID). 07:26:43.792 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown initiated... 07:26:43.799 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown completed., create-admin=exit 0: ...sfully validated 26 migrations (execution time 00:00.012s) Administrator 'gatebadmin' created. 07:26:45.411 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown initiated... 07:26:45.418 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown completed., register-volume=exit 0: ...cec35e6d Add it to storageRoots in the installation configuration, then run init-volume. 07:26:46.423 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown initiated... 07:26:46.428 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown completed.}

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (6/10):

```
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [c0ad06dc-35d8-4261-8cf4-921079c0d066 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/934e2fbe-6741-43ce-a11a-431f31113772 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/88847cbf-aa14-466e-bf2d-e45987c4f2cd | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: fresh read while alive [READY/b395795a-5192-46a9-9e38-472278ed239c], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read AFTER_M3; receipts of the kind for the in-doubt attempt 0 (all attempts 1); final R [truncated; full text in the artifact]
Proof 1 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject P1b did not answer 'reclaim-hold 01a23ac6-6b01-7220-b378-bbe166448e07' within PT2M at Launcher.command:215 at Proof1Services.caseB:265 at ItemRunner.guarded:33 at Proof1Services.run:82

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (5/10):

```
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 05127744-09a1-4cdc-b234-97f62ea793de; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/05127744-09a1-4cdc-b234-97f62ea793de X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 5e080154-232d-4bcc-8728-d8672916f8dd; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/5e080154-232d-4bcc-8728-d8672916f8dd X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt fef8b032-5d4a-46c2-a0da-24036360c444; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/fef8b032-5d4a-46c2-a0da-24036360c444 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/c47ea7e0-6ca7-45bd-8a5d-e9fd073430a8 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/222c7be0-faa4-4360-90a7-306eb4119ac1/gateb-host-d01bb9eedc], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/222c7be0-faa4-4360-90a7-306eb4119ac1/gateb-host-d01bb9eedc; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/4bfa9737-2053-443a-822d-aa4aff05aca2/gateb-host-01cc4a7819], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/4bfa9737-2053-443a-822d-aa4aff05aca2/gateb-host-01cc4a7819; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (4/10):

```
Proof 1 | (f) | OBSERVED-PASS | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY :: REBIND/terminate: fresh read while alive [OFFLINE/21320475-2338-4892-8f82-1b9df7243a6f/gateb-host-7b219c7a37], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/a76c38ce-9b78-41b7-966f-9b78f74d6d45/gateb-host-7b219c7a37-rebound; every READY digest from a validation report true | REBIND/release: fresh read while alive [OFFLINE/34c3d329-7448-45cc-aacf-fa62ca37f21e/gateb-host-f2d0445745], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/dd1e1329-9adf-46f0-b1a8-302360446a3f/gateb-host-f2d0445745-rebound; every READY digest from a validation report true | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-edbb5b166b-rebound (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/69e0dfe4-5e3f-4219-a8a5-6a41704b8f51 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/019f4db2-20bf-4a64-9269-31998f18f3d9 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (3/10):

```
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {5327}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {5424}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 5589 blocked by {5563}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 5668); EDT backend 5642 blocked by {5668}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-PASS | late claimant b4f143d2-84cb-4b74-8709-d42fd57af892 after discovery: settlement EDT rolled back with only its prefix and the unlocked re-read true (1 such transaction(s)); rediscovered settlement committed with the claimant in its prefix true; its claim released true; quarantine QUARANTINED; W2 lockHeld=true refusal=none state=COMPLETED null; violations 0
Proof 1 | (c) | OBSERVED-PASS | orphan backend 5781 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (2/10):

```
Proof 2 | (m) | OBSERVED-FAIL | branches (requested->reached) [UNVERIFIED->UNVERIFIED, ABSENT->ABSENT, CANCELLED_COPY->CANCELLED_COPY]; each refused with no Q/U/claim/staging change while the live owner held the interval (its advisory backend terminated), then finalized after its confirmed exit with every O-writing step an EDT; FAILURES: [UNVERIFIED: finalization perform-cancel performed=true state=CANCELLED, violations [conn 13 (cmd-2): prefix not in ascending uuid order: [01a23ace-8368-76a4-bb5d-4cf2dffadda0, 01a23ace-8368-76a4-bb5d-4cf2dffadda0]], unclassified 0]
Proof 2 | (p) | OBSERVED-FAIL | pg_stat_activity unreadable by the runtime role (Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for view pg_stat_activity]): while W1 lived W2 process lockHeld=false refusal=none state=PROMOTING null; after W1's confirmed exit PROMOTING with verified bytes false. Rows-hidden variant: not separately constructible (the census is unreadable as a whole here); the reclaim authority never reads it
Proof 2 | (g) | OBSERVED-FAIL | LOCAL KERNEL STALL (device-mapper suspend; NFS reconnection deferred, AU-7): stalled copy and stalled rename, writer killed during each stall; the killed process persisted until the stall ended and the follower acted only after its exit was confirmed; late write-back observed; one verified result each; FAILURES: [g1: Row[state=COMPLETED, interval=null, host=null, pid=0, targetCreated=false, fileId=01a23ace-efda-7186-8c7f-0778bdcd44b6, message=null] absent exit during stall Optional.empty, g2: Row[state=COMPLETED, interval=null, host=null, pid=0, targetCreated=false, fileId=01a23acf-1a76-7878-a58c-dc12b4d1969c, message=null] quarantine QUARANTINED]
Proof 2 | (f) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject F2o1 did not answer 'reclaim-hold 01a23acf-241d-746a-9bfd-322864d7c7a4' within PT2M at Launcher.command:215 at Proof2Extra.caseF:728 at ItemRunner.guarded:33 at Proof2Runner.run:93
Proof 2 | (d) | OBSERVED-PASS | d1 uncommitted acquisition; d2 unknown acquire COMMIT (committed, ended); d3 T-e refused until the administrative role ended the backend; d4 T-f stale EDT rolled back after the reclaim; d5 Q and d6 U EDTs of a dead owner validated by the interval
Proof 2 | (n) | OBSERVED-PASS | former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: reclaim after the writer's confirmed exit independent of the label, the former backend alive and not terminated; its stale statement then found no row and ended; zero 40P01
Proof 2 | (b)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (g)-NFS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
F-O | paths | OBSERVED-FAIL | 13 EDTs; prefix-first/order violations 1 [conn 73 (cmd-4): prefix not in ascending uuid order: [01a23ac4-d609-7031-9056-9d9eb85a5676, 01a23ac4-d609-7031-9056-9d9eb85a5676]]; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=26, EDT with O prefix (1 row)=7, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=6, single-row receiver renewal (terminal)=2}; paths not exercised: none; cancel performed=true state=CANCELLED; U release resolution=NOT_ARCHIVAL open=false
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 5285, blocked by {5274}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE L16 (1/10):

```
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [8612] terminated by the admin role; W2: process lockHeld=true refusal=01a23acc-76bd-79d3-9faa-bfda32300a79:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 137; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23acc-8367-7b02-8b0f-af4beade3dd1:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23acc-8742-754f-88fe-3bcdce44fe5f:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23acc-8742-754f-88fe-3bcdce44fe5f:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23acc-a692-7fb3-adad-c97d638e8dd8:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23acc-b959-74f0-be6a-6247cfd869b8:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=8927,_backendStart=2026-12-03_07:27:05.136556+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [8927] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-FAIL | LOCAL KERNEL STALL (device-mapper suspend; not NFS): W1 blocked in the kernel (9161 D percpu_rwsem_wait; ); W2 attempts during the stall 6, all without effect true; W1 after resume COMPLETED, bytes absent
Proof 2 | (e) | OBSERVED-FAIL | renewal loss with a live receiver -> ABANDONED, staging kept while the receiver may write, then the receiver's own cleanup (e1) or recovery's after its confirmed exit (e2); no STAGED and no File; actively renewing slow upload unchanged (e3); FAILURES: [e3: an actively renewing slow upload changed: RECEIVING / receive-hold op=01a23acd-4513-73ac-a9ae-3b3f9d4ba626 state=ABANDONED]
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}

```

### Shakedown / W16 (NOT GATE B EVIDENCE): success
- warning — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16:

```
1 further annotation(s) not shown; see the artifact
```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (9/10):

```
Proof 2 | (h) | OBSERVED-PASS | same JVM, second pass while the first's effect runs: process lockHeld=true refusal=01a23add-ed3d-7104-a4f8-60850fa597af:_interval_active_in_this_JVM state=PROMOTING null; interval unchanged and no E-1 attempt against itself: true; first pass then process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (i) | OBSERVED-PASS | token naming another host: W2 process lockHeld=true refusal=01a23add-f53d-74c2-abdf-b09a9414582d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; again after 3 s: process lockHeld=true refusal=01a23add-f53d-74c2-abdf-b09a9414582d:_token_names_another_host_(gateb-other-host);_administrative_resolution_only state=STAGED null; token unchanged, no reclaim, state STAGED. Unreadable-identity variant: see P1 (REFUSE classification) — not exercised here
Proof 2 | (j) | OBSERVED-PASS | 55P03 refusals while the surviving former backend held O; no termination; its stale EDT rolled back; reclaim committed once after it ended; lock_timeout 55P03 under a table lock: process lockHeld=true refusal=01a23ade-2043-7ee4-aed3-cb408b302dda:_operation_row_busy_(55P03);_retried_later,_nothing_inferred state=PROMOTING null
Proof 2 | (k) | OBSERVED-PASS | unknown own acquire with its backend still present: W1 process lockHeld=true refusal=01a23ade-3837-7178-a692-121c62632a6e:_own_token_transaction_outcome_unknown;_backend_still_present_(Backend[pid=5584,_backendStart=2026-12-03_07:46:11.819223+00]) state=STAGED null; no effect (state STAGED, token null); the exact backend [5584] was still present after the bound and was not signalled; after it ended: token null; next pass: process lockHeld=true refusal=none state=COMPLETED null
Proof 2 | (o) | OBSERVED-PASS | an unrelated live backend with W1's label was not terminated (alive true) and the reclaim proceeded: COMPLETED
Proof 2 | (q) | OBSERVED-PASS | persistent 55P03 from a live holder of O: subject stayed refused (PROMOTING), holder not terminated (alive true); after the holder ended: COMPLETED
Proof 2 | (b) | OBSERVED-INCONCLUSIVE | OD-R5: no Windows real-kernel stall method; LABELLED JAVA-SEAM TEST, the real-kernel claim is not credited. Java-seam observation: W2 attempts while W1 was blocked 4, without effect true; W1 then COMPLETED
Proof 2 | (e) | OBSERVED-FAIL | renewal loss with a live receiver -> ABANDONED, staging kept while the receiver may write, then the receiver's own cleanup (e1) or recovery's after its confirmed exit (e2); no STAGED and no File; actively renewing slow upload unchanged (e3); FAILURES: [e3: an actively renewing slow upload changed: RECEIVING / receive-hold op=01a23ade-d05d-7520-887e-9b9e09a1c96b state=ABANDONED]
Proof 2 | (l) | OBSERVED-PASS | 25 rounds of concurrent EDTs (both discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, stale-CAS recovery passes and token transactions; no retries; 40P01: 0; outcome kinds {edt=62, note=50, reclaim-hold=13, recover=25, receive-hold=1}
Proof 2 | (m) | OBSERVED-FAIL | branches (requested->reached) [UNVERIFIED->UNVERIFIED, ABSENT->ABSENT, CANCELLED_COPY->CANCELLED_COPY]; each refused with no Q/U/claim/staging change while the live owner held the interval (its advisory backend terminated), then finalized after its confirmed exit with every O-writing step an EDT; FAILURES: [UNVERIFIED: finalization perform-cancel performed=true state=CANCELLED, violations [conn 13 (cmd-2): prefix not in ascending uuid order: [01a23ae0-27ca-7ded-b905-cf8257e307a2, 01a23ae0-27ca-7ded-b905-cf8257e307a2]], unclassified 0]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (8/10):

```
Proof 1 | (k) | OBSERVED-PASS | phase3-accepted and phase4-legacy builds, 7 commands each, with the old configuration and the retired (rotated) credential, and with the new supported configuration: database mutation none true; protected filesystem effect none true; per command: {genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential status=exit 3: ...vailable: PSQLException: FATAL: password authentication failed for user "gateb_legacy_78fccdbe" Ready : NO 07:41:03.413 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown initiated... 07:41:03.422 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-status - Shutdown completed., genealogy-archive-phase3-accepted-c494d6a.jar new-config status=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential migrate=exit 3: ...ri.HikariDataSource -- gas-migrate - Start completed. 07:41:14.567 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown initiated... 07:41:15.153 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-migrate - Shutdown completed. Database problem: Failed to obtain JDBC Connection, genealogy-archive-phase3-accepted-c494d6a.jar new-config migrate=exit 2: Installation configuration is invalid: - Unknown configuration key 'archive' (allowed: database, files, logging, server, storageRoots) - Unknown configuration key 'installation' (allowed: database, files, logging, server, storageRoots), genealogy-archive-phase3-accepted-c494d6a.jar old-config+retired-credential init-volume=exit 3: ...n failed  [truncated; full text in the artifact]
Proof 1 | (a) | OBSERVED-INVALID | legacy installation not established: {init-archive=exit 0: ...do not copy this database to start an unrelated archive (that would duplicate the Archive ID). 07:45:37.525 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown initiated... 07:45:37.529 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-init-archive - Shutdown completed., create-admin=exit 0: ...sfully validated 26 migrations (execution time 00:00.017s) Administrator 'gatebadmin' created. 07:45:39.479 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown initiated... 07:45:39.485 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-create-admin - Shutdown completed., register-volume=exit 0: ...ab9e28ac Add it to storageRoots in the installation configuration, then run init-volume. 07:45:41.092 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown initiated... 07:45:41.097 [main] INFO com.zaxxer.hikari.HikariDataSource -- gas-register-volume - Shutdown completed.}
Proof 1 | NAS | OBSERVED-NOT_RUN | D4-37 AU-7 (NFS deferred)
Proof 2 | (a) | OBSERVED-PASS | W1 blocked mid-write (Java seam); its advisory backend(s) [9052] terminated by the admin role; W2: process lockHeld=true refusal=01a23add-d2f9-7efd-84a2-f94f86941e73:_former_writer_not_excluded:_SAME:_start_instants_equal state=PROMOTING null; W2 changed nothing (interval, state, target bytes) while W1 lived: true; W1 then completed on new connections (T-d): COMPLETED, bytes 3158073:acdac2094041508e expected 3158073:acdac2094041508e
Proof 2 | (c) | OBSERVED-PASS | W1 killed mid-write (exit parent exit 1; OS enumeration: pid absent); W2 reclaim events 1; final COMPLETED; bytes 3158073:64c36ad79543e47c expected 3158073:64c36ad79543e47c; operations with a File: 1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (7/10):

```
Proof 1 | (o) | OBSERVED-FAIL | unknown COMMIT by kind: SEED and ARCHIVE_INITIALIZED all-or-none; ENTER_OFFLINE, REBIND and READY by the exact receipt; success never identified from the mode alone :: SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/d99fbe90-cf66-4fd2-9642-f961d34dd5fc — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/20df9a94-58e1-4e18-abcf-d50793c154a0 | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; B-4 not repeated (refused: B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ENTER_OFFLINE/terminate: fresh read while alive [READY/d607ab14-4fcd-4d5d-a882-7bc88b15aeec], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read AFTER_M3; receipts of the kind for the in-doubt attempt 0 (all attempts 1); final R [truncated; full text in the artifact]
Proof 1 | (b) | OBSERVED-INVALID | harness defect: case aborted: java.io.IOException: subject P1b did not answer 'reclaim-hold 01a23ad6-fdf4-74fb-8bc0-5049ba68e8e5' within PT2M at Launcher.command:215 at Proof1Services.caseB:265 at ItemRunner.guarded:33 at Proof1Services.run:82
Proof 1 | (g) | OBSERVED-FAIL | service gateb-p1g22a78a with a restart policy: NEGATIVE CONTROL (restart policy left enabled; producer killed, manager restarted it as pid 3516): entry M-4 refused: producer service(s) able to run or restart: [gateb-p1g22a78a start=auto failureActions=[restart/2000] state=STOPPED]; SUPPORTED PATH: frozen at M-2, entry M-4 refused: a compatible producer holds the fence, X-3 (d) restored not reached; configuration before WINDOWS|gateb-p1g22a78a|failureflag=0|start=auto|reset=3600|actions=restart/2000|running=RUNNING / after ; started again (X-4 analogue) pid 0

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (6/10):

```
Proof 1 | (j) | OBSERVED-PASS | unknown READY COMMIT with the backend alive; exact-receipt classification only after the backend is gone :: READY/terminate: fresh read while alive [OFFLINE/41ccd5c8-eb4d-48c2-8156-dfcbe5a5cb40/gateb-host-a9e7da8356], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/41ccd5c8-eb4d-48c2-8156-dfcbe5a5cb40/gateb-host-a9e7da8356; every READY digest from a validation report true | READY/release: fresh read while alive [OFFLINE/347ce77f-53d5-40cb-8294-eb1247cee75f/gateb-host-e93222224d], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read AFTER_X2; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/347ce77f-53d5-40cb-8294-eb1247cee75f/gateb-host-e93222224d; every READY digest from a validation report true (receipts: OD-5 dedicated-table stand-in)
Proof 1 | (n) | OBSERVED-PASS | history committed, MIGRATED receipt absent: reconciled from the validated history; a mismatching receipt is not accepted :: MIGRATED/after the last migration commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: []; none; MIGRATED receipts 9005:true; history top 9005 | MIGRATED/after an intermediate commit: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9004; not accepted: []; continued to 9005 and wrote the ordinary MIGRATED receipt; MIGRATED receipts 9004:true,9005:false; history top 9005 | MIGRATED/mismatching MIGRATED receipt: fresh read while alive [n/a], decision requested while alive null, decided null; attempting backends confirmed gone true; written reconciled at 9005; not accepted: [e8b0c3cc-b252-44b6-8139-d0e880ce25d3 (final 9006 != history 9005)]; none; MIGRATED receipts 9006:false,9005:true; history top 9005 (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (5/10):

```
Proof 1 | (h) | OBSERVED-FAIL | bootstrap from a pristine database: crash during B-3, crash after B-4, interrupted B-5, unknown COMMITs at B-3 (SEED) and B-4 (ARCHIVE_INITIALIZED) with the backend alive; one Archive ID or refusal :: bootstrap/path: fresh read while alive [n/a], decision requested while alive null, decided null; M-1 PRISTINE; re-entry PRE_TABLE M-1 PRISTINE; re-entry INSIDE_ATTEMPT; configured expected ID readable false; B-6 M-1 INITIALIZED; B-5 recovered from the receipt true; second B-4 refused (B-4 refused: not OFFLINE in this attempt with a PRISTINE SEED and no archive row); archive rows 1, ARCHIVE_INITIALIZED 1, SEED 1; final READY | SEED/terminate: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided REFUSE; after the decision: 0 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/475acb87-d117-483b-bf65-eded3bb230c2 — REFUSE because the SEED transaction committed without its Flyway history row (history in a separate transaction; GAS-GB-PREP-010) <expected NOT_COMMITTED> | SEED/release: fresh read while alive [1 installation_state tables], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; after the decision: 1 history rows, 1 installation_state tables; re-entry read INSIDE_ATTEMPT; SEED receipts 1; installation_state OFFLINE/70964a82-2504-4b73-a51f-4a69d82ea5cf | ARCHIVE_INITIALIZED/terminate: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; B-4 retried once; archive rows 1, ARCHIVE_INITIALIZED receipts 1 | ARCHIVE_INITIALIZED/release: fresh read while alive [0 archive rows], decision requested while alive UNDECIDED_BACK [truncated; full text in the artifact]
Proof 1 | (i) | OBSERVED-PASS | crashes after M-2, M-3, M-6, X-2 and during each X-3 action; recovery reads the actual state (§6.6) :: crash/after M-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M2 (X-3 state {a=false, b=false, c=true, d=false}); attempt 87c545c7-486f-45df-b923-76c0c88054b1; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/87c545c7-486f-45df-b923-76c0c88054b1 X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-3: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_M3 (X-3 state {a=false, b=false, c=false, d=false}); attempt 8195e34f-513a-4774-be71-68dd0f2b14ba; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 0; final READY/8195e34f-513a-4774-be71-68dd0f2b14ba X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after M-6: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read INSIDE_ATTEMPT (X-3 state {a=false, b=false, c=false, d=false}); attempt 1a036146-3e88-46d4-8d7b-0d8eb65c415c; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/1a036146-3e88-46d4-8d7b-0d8eb65c415c X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/after X-2: fresh read while alive [n/a], decision requested while alive null, decided null; re-entry read AFTER_X2 (X-3 state {a=false, b=false, c=false, d=false}); attempt unchanged; ENTER_OFFLINE receipts 1; READY receipts for the crashed attempt 1; final READY/decc41fe-d77c-4962-9354-acac6079fa0a X-3 {a=true, b=true, c=true, d=true}; every READY digest validated true | crash/during X-3 after (a): fresh read while alive [n/a [truncated; full text in the artifact]

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (4/10):

```
Proof 1 | (l) | OBSERVED-PASS | runtime refused: {M-6 CAS on installation_state=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table installation_state], receipt insert=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for table gateb_maintenance_receipt], migration DDL=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied for schema gas], M-3 NOLOGIN of itself=Attempt[ok=false, sqlState=42501, detail=ERROR: permission denied to alter role]}; non-superuser admin completed M-1..M-6, X-1..X-3: true
Proof 1 | (m) | OBSERVED-PASS | wrong archive and host refused at M-1, missing and replaced fence object at M-4, each before migration, termination (a runtime canary survived) or binding change
Proof 1 | (e) | OBSERVED-FAIL | 3-step chain V9003..V9005 (test-only location); fault after step 2; step 3 COMMIT held at the barrier with the original Flyway backend alive; classification by the history only after that backend is confirmed gone :: migration V9005/terminate: fresh read while alive [9001,9002,9003,9004], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; migration effect at the decision: 1 gateb_p1e_step3 tables; history said NOT COMMITTED; the rerun failed: org.flywaydb.core.internal.exception.FlywayMigrateException: Failed to execute script V9005__gateb_test_only_proof1e_step3.sql
Proof 1 | (f) | OBSERVED-PASS | REBIND unknown COMMIT with the backend alive (both outcomes), and a crash after the rebind transaction before READY :: REBIND/terminate: fresh read while alive [OFFLINE/a76f8739-02e4-46e2-9def-2cf5c97060e1/gateb-host-8ed691d20e], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided NOT_COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/cca65aca-e4b8-4e69-98cd-8e0a1bd51cfd/gateb-host-8ed691d20e-rebound; every READY digest from a validation report true | REBIND/release: fresh read while alive [OFFLINE/9b6f2c9a-c31e-448b-a6ec-2dba20eca007/gateb-host-7d6a9226fc], decision requested while alive UNDECIDED_BACKEND_PRESENT, decided COMMITTED; recovery read INSIDE_ATTEMPT; receipts of the kind for the in-doubt attempt 1 (all attempts 1); final READY/a0129894-8937-408d-b073-fc8df3efbd0b/gateb-host-7d6a9226fc-rebound; every READY digest from a validation report true | REBIND/crash-before-READY: fresh read while alive [n/a (committed before the crash)], decision requested while alive null, decided COMMITTED; re-entry read INSIDE_ATTEMPT; second rebind refused; REBIND receipts 1; final READY/gateb-host-8172c4c193-rebound (receipts: OD-5 dedicated-table stand-in)

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (3/10):

```
P2 | 3 | OBSERVED-PASS | released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: {kill-earlierExits=[exit-kill-2-3{pid=8200, account=NT SERVICE\GasGatebFenceWeb3, user=GasGatebFenceWeb3}: SCM: service GasGatebFenceWeb3 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent], kill={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM: service GasGatebFenceWorker4 STOPPED, WIN32_EXIT_CODE 1067; OS enumeration: pid absent, afterAllExited=ACQUIRED}, normal-exit-earlierExits=[exit-normal-exit-3-7{pid=7000, account=NT SERVICE\GasGatebFenceWeb7, user=GasGatebFenceWeb7}: SCM wrapper pid 6348 alive; its children [] no longer include 7000 (CIM parent enumeration); OS enumeration: pid absent], normal-exit={whileOneLives=REFUSED a compatible producer holds the fence, lastExit=SCM wrapper pid 2104 alive; its children [] no longer include 10204 (CIM parent enumeration); OS enumeration: pid absent, afterAllExited=ACQUIRED}}
P2 | 4 | OBSERVED-PASS | held through GC pressure, shutdown hooks and a partial startup failure: {gc=2026-12-03T07:32:18.134511800Z DONE gc gc pressure applied, 7409056 free, exclusiveAfterGc=REFUSED a compatible producer holds the fence, exclusiveDuringShutdownHook=REFUSED a compatible producer holds the fence, partialStartup=HELD shared=true; exclusive REFUSED a compatible producer holds the fence}
P2 | 5 | OBSERVED-PASS | NEGATIVE CONTROL (outside supported conditions), control run and recorded: release not observed after a second channel was opened and closed in the producer JVM (before: REFUSED a compatible producer holds the fence; after: REFUSED a compatible producer holds the fence). PASS here means only that the control was run validly; it changes no supported-path criterion
P2 | 7 | OBSERVED-PASS | missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): {missing={producerStartup=REFUSED fence object unreadable: NoSuchFileException, maintenance=REFUSED fence object unreadable: NoSuchFileException}, replaced={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, re-created={producerStartup=REFUSED fence object replaced or re-created: not the provisioned object, maintenance=REFUSED fence object replaced or re-created: not the provisioned object}, replacedWhileHeld=REFUSED fence object replaced or re-created: not the provisioned object}
P2 | 8 | OBSERVED-PASS | a child of the producer did not hold the fence after the producer died (child alive): ACQUIRED
P2 | 9 | OBSERVED-PASS | symbolic link and directory junction refused: {C:\gateb-work-f307545b\filelink-12\fence=REFUSED symbolic link in path: C:\gateb-work-f307545b\filelink-12\fence, C:\gateb-work-f307545b\dirlink-12\fence-12=REFUSED path is not canonical (link, junction or alias)}
Proof 1 | (c) | OBSERVED-PASS | orphan backend 8168 drained true, confirmed absent true; its update never committed true; runtime login refused during OFFLINE true; READY restored with ENTER_OFFLINE and READY receipts (OD-5 stand-in)
Proof 1 | (d) | OBSERVED-PASS | M-5: M-5 refused: prepared transaction present (never resolved automatically); prepared transaction still present afterwards (never resolved automatically): true

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (2/10):

```
P1 | 1 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: live present=false, Web observes Worker: after confirmed exit present=false class=ABSENT, Worker observes Web: live present=false, Worker observes Web: after confirmed exit present=false class=ABSENT, administrator observes Worker: live present=true, administrator observes Worker: after confirmed exit present=false class=ABSENT, same account: live present=true, same account: after confirmed exit present=false class=ABSENT]
P1 | 2 | OBSERVED-FAIL | FAILS: [Web observes Worker: LIVE recorded process classified ABSENT, Worker observes Web: LIVE recorded process classified ABSENT]; [Web observes Worker: startInstant present, ABSENT, Worker observes Web: startInstant present, ABSENT, administrator observes Worker: startInstant present, SAME, same account: startInstant present, SAME] (an EMPTY start instant must refuse: safe, an availability finding)
P1 | 3 | OBSERVED-FAIL | [Web observes Worker: dead -> ABSENT (no_process_with_pid_4688); live -> ABSENT (no_process_with_pid_4688), Worker observes Web: dead -> ABSENT (no_process_with_pid_2768); live -> ABSENT (no_process_with_pid_2768), administrator observes Worker: dead -> ABSENT (no_process_with_pid_9512); live -> SAME (start_instants_equal), same account: dead -> ABSENT (no_process_with_pid_7992); live -> SAME (start_instants_equal)]; query errors refuse (classifier rule, self-checked)
P1 | 4 | OBSERVED-PASS | java 2026-12-03T07:26:31.840Z -> canonical 2026-12-03T07:26:31.840Z -> timestamptz 2026-12-03T07:26:31.840Z exact; OS source Win32_Process.CreationDate raw 134407563918408940 (derived 2026-12-03T07:26:31.840894Z)
P1 | 5 | OBSERVED-FAIL | repeated reads over 180 s (9 samples) and across a +90 s / -90 s clock step: [sample 0 classified the live process ABSENT, sample 1 classified the live process ABSENT, sample 2 classified the live process ABSENT, after the clock step the live process was classified ABSENT, after stepping back the live process was classified ABSENT, sample 3 classified the live process ABSENT, sample 4 classified the live process ABSENT, sample 5 classified the live process ABSENT, sample 6 classified the live process ABSENT]; [t+0: ABSENT start=no-handle, t+1: ABSENT start=no-handle, t+2: ABSENT start=no-handle, after +90 s step: ABSENT start=no-handle, after stepping back: ABSENT, t+3: ABSENT start=no-handle, t+4: ABSENT start=no-handle, t+5: ABSENT start=no-handle, t+6: ABSENT start=no-handle]
P1 | 6 | OBSERVED-PASS | SIMULATED reuse (live pid, recorded start - 1 s): DIFFERENT; same record: SAME; REAL reuse achieved for pid 9972: recorded (dead) process classified DIFFERENT
P2 | 1 | OBSERVED-PASS | shared lock from 2 JVMs under [Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWeb], Account[kind=winsw-virtual, name=NT SERVICE\GasGatebFenceWorker]]: [holder-1-0{pid=8548, account=NT SERVICE\GasGatebFenceWeb0, user=GasGatebFenceWeb0} HELD shared=true, holder-1-1{pid=6688, account=NT SERVICE\GasGatebFenceWorker1, user=GasGatebFenceWorker1} HELD shared=true]
P2 | 2 | OBSERVED-PASS | exclusive attempt while every holder lives: REFUSED a compatible producer holds the fence
P2 | 6 | OBSERVED-PASS | no silent upgrade (every lock reported shared) and no serialisation (all 2 held at once; each holder's own wait from start to lock [367, 16] ms; launches took 17454 ms); OS view: java.exe           pid: 8548   type: File           480: C:\gateb-fence-f307545b\fence-1

```
- notice — HARNESS SHAKEDOWN — NOT GATE B EVIDENCE W16 (1/10):

```
12.1 | B | OBSERVED-PASS | B-2: REFUSED operation_row_busy_(55P03);_retried_later,_nothing_inferred; interval unchanged true, events 0; B-3 fresh attempt after the holder ended: HELD interval=01a23ae4-7966-7e89-852f-84190151825c, reclaim events 1
12.1 | A | OBSERVED-PASS | run success: R=4384; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ae4-a54d-7a7d-870f-e0a9ac9412a3 / HELD interval=01a23ae4-a5d8-7444-b379-88ff80c9be2c; A-5 R acquired [01a23ae4-8f9e-7ba1-8466-6f7137d4298e]; A-6 blockers {4384}; replacement COMMITTED; A-10 only B.receiver_alive_at by R || run timeout: R=8304; A-2 acquired []; A-3 R alive after W1's confirmed exit; A-4 HELD interval=01a23ae4-d2f0-7981-8682-425104063df4 / HELD interval=01a23ae4-d39d-70c6-bb83-6bd09935e0d8; A-5 R acquired [01a23ae4-bcef-7df3-b3c3-23fe8b68d904]; A-6 blockers {8304}; replacement FAILED sqlstate=55P03 PreparedStatementCallback; uncategorized SQLException for SQL [SELECT operation_id FROM gas.file_operation  WHERE operation_id = ? AND effect_interval_id = ?    FOR NO KEY UPDATE ]; SQL state [55P03]; error code [0]; ERROR: canceling statement due to lock timeout   Where: while locking tuple (0,17) in relation "file_operation"; A-10 only B.receiver_alive_at by R
12.1 | C | OBSERVED-PASS | CHARACTERISATION ONLY (never validation): B locked before A (instrumentation [01a23ae4-f065-7658-9bf7-049ac0bc8103] at B's barrier); prefix A held, then waited on B (blocked by {9888}, multi-row backend 9888); after the barrier: multi-row updated 2, prefix sqlstate=40P01 ERROR: deadlock detected
F-O | paths | OBSERVED-FAIL | 13 EDTs; prefix-first/order violations 1 [conn 73 (cmd-4): prefix not in ascending uuid order: [01a23ad3-9762-7eb4-b676-13094cb7d73e, 01a23ad3-9762-7eb4-b676-13094cb7d73e]]; unclassified O writes 0; classes {token transaction (T-1 / T-4 / T-6, outermost)=26, EDT with O prefix (1 row)=7, single-statement EDT carrying the interval predicate=22, terminal single-row bookkeeping write without predicate (inventory classification: Gate C): attempts = attempts + 1, updated_at = clock_timestamp()=4, re-assertion of an operation already in the prefix=4, EDT with O prefix (2 rows)=6, single-row receiver renewal (terminal)=2}; paths not exercised: none; cancel performed=true state=CANCELLED; U release resolution=NOT_ARCHIVAL open=false
F-O | opposite | OBSERVED-PASS | EDT1 discovered (C, A) and held; EDT2 discovered (B, A, C) and waited (backend 8844, blocked by {6304}); both took the prototype's UUID-ordered prefix; EDT1 COMMITTED, EDT2 COMMITTED; prefix-first/order violations 0; zero 40P01 true
F-O | renewal | OBSERVED-PASS | order 1: EDT held the operation, the receiver's renewal waited (blocked by {5580}), EDT COMMITTED; order 2: renewal held after its row lock (barrier), EDT waited (blocked by {6964}), EDT COMMITTED; violations 0; zero 40P01 true
F-O | stale-cas | OBSERVED-PASS | EDT first: CAS backend 2464 blocked by {2060}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true || CAS first: CAS at barrier (backend 7296); EDT backend 2664 blocked by {7296}; EDT COMMITTED; CAS abandoned=1 examined=1 failed=0; final state ABANDONED; violations 0; zero 40P01 true
F-O | late | OBSERVED-PASS | late claimant 71d9f41a-6410-43ee-b73d-baea945d4cab after discovery: settlement EDT rolled back with only its prefix and the unlocked re-read true (1 such transaction(s)); rediscovered settlement committed with the claimant in its prefix true; its claim released true; quarantine QUARANTINED; W2 lockHeld=true refusal=none state=COMPLETED null; violations 0

```

**Builder's classification (sd-20261203-10, commit `229b7d4`; scope P1, P2, Proof 1, Proof 2, 12.1, F-O).**
- *Harness defects confirmed fixed:* P2 3 and 4 now observed PASS on Windows (normal and shutdown-hook exits of WinSW
  subjects confirmed through the wrapper's child list); P1 6 now achieves **real** PID reuse on Windows (the harness's
  own handle to the dead subject had prevented reuse) and classifies the dead record DIFFERENT, so the earlier
  INCONCLUSIVE was an incomplete harness, not a platform limitation.
- *Substantive observations, unchanged:* P1 5 on Linux (clock step: DIFFERENT); P1 1-3 and 5 on Windows (cross virtual
  account: ABSENT) — GAS-GB-PREP-009 items 6 and 7. Proof 1 (e), (h), (o) SEED/terminate — GAS-GB-PREP-010.
- *Prototype observations (new, GAS-GB-PREP-011):* Proof 1 (g) on Linux — M-2's `systemctl mask` cannot mask a unit whose
  file is in `/etc/systemd/system`, which is where the accepted installer (`deploy/linux/install.sh`) puts the units (the
  negative control refused as required); Proof 1 (g) on Windows — the frozen service reported STOPPED while its producer
  process still held the fence, so M-4 refused (safe; the supported path now waits for the process and retries);
  Proof 2 (p) — with `pg_stat_activity` unreadable the token transactions (which read the own backend's row for T-2)
  could not run, so reclaim never completed after the writer's exit (fail-closed, but the census is an input).
- *Observed as expected:* Proof 1 (c), (d), (f) (REBIND both outcomes and crash before READY), (i), (j), (k) (legacy
  builds: zero database and protected-filesystem change), (l), (m), (n); 12.1 A, B, and C (characterisation:
  "REPRODUCED", 40P01 between the superseded multi-row renewal and a UUID-ordered prefix, B locked before A by
  instrumentation); F-O opposite, renewal, stale-cas, late; Proof 2 (a), (c), (d), (h)-(l), (n), (o), (q); (b) Windows
  labelled Java seam INCONCLUSIVE (OD-R5).
- *Harness defects (fixed after this run):* application-subject commands sent through the generic-subject `command`
  (Proof 1 (b), Proof 2 (f)); target hashes read from the original volume instead of the stall volume (Proof 2 (b) Linux
  "bytes absent", (g)); the e3 held body ended early, so the slow upload could not complete (Proof 2 (e)); the legacy
  `register-volume` output was truncated before its volume ID was parsed (Proof 1 (a)); the F-O analyzer reported the same
  row locked twice in one prefix as an order violation (F-O paths, Proof 2 (m) UNVERIFIED) — a repeated lock of a row the
  transaction already holds acquires nothing and is now counted as a re-assertion (self-checked).
