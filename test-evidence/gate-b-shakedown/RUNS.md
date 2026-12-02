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

