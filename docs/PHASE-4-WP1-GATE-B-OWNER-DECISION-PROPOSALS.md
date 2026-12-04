# Phase 4 WP1 — Gate B consolidated owner-decision proposals (D4-39 corrective work)

**PROPOSALS ONLY — not approved revisions.** Nothing here changes the accepted Architecture C contract (Draft 7,
`5cfb0b4`), the Gate B plan (Revision 6, `709da2c`) or any recorded decision. Every observation cited is a
**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE**. AU-9, Gate C and WP2 remain held. Evidence details:
[`PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md`](PHASE-4-WP1-GATE-B-PREPARATION-CORRECTIONS.md).

Proposed decisions D-1…D-6 are listed in priority order. Each asks only for the authority named in its last row.

## D-1 — Process identity representation and namespace policy (GB-IR-01, PREP-009)

| | |
|---|---|
| Governing requirement | Contract §5.3 E-1/E-2 (former writer excluded by `(pid, start)`), §5.1/§5.4 token fields, Proof 2 (f)/(q); plan §5.1 P1 |
| Demonstrated problem | Baseline `ProcessHandle` identity: Linux start instant recomputed from the wall clock (live process read DIFFERENT after a ±90 s step: SD-07, sd-15 L16/L18); Windows cross-account open denied and read ABSENT (SD-07, sd-15 W16/W18 P1-1…3, 5), causing live-owner reclaim in Proof 2 (f) (SD-11/13, sd-15) |
| Alternatives investigated | (A) **OS-derived candidate** `OsProcessIdentity` (Linux kernel start ticks, initial PID namespace, hidepid-aware; Windows query-limited open + complete system process list): implemented and shaken down. (B) Shared service account or SeDebugPrivilege: rejected (D4-39 B; broadens access). (C) Broker process or native library: not built (dependency and lifecycle burden; not authorized). (D) Process-held OS lock as a liveness witness (kernel releases it at exit; clock- and PID-reuse-immune): considered; a different identity mechanism, not built. (E) Fail-closed refusal on any ambiguity alone: insufficient (strands recovery) |
| Supporting evidence | sd-15: Linux candidate SAME at every sample across the clock step (P1-5) while the baseline FAILED in the same cells; P1-1…3 and 6 (real PID reuse) PASS on all four cells; Windows cross-account live owner → REFUSE ("listed but not openable"), after confirmed exit → ABSENT, so recovery proceeds; Proof 2 (f) Linux PASS with positive and rejection controls. sd-17: Windows Proof 2 (f) with the candidate actually in effect (§12) |
| Contrary evidence / limits | Windows cross-account: the candidate cannot read the creation time, so a PID reused by an inaccessible process keeps the token refused until that process exits (availability only). Windows reboot and clock-step stability observed only for the administrator observer. Linux boot identity not in the representation (a post-reboot PID with identical start ticks reads SAME → refusal only). Containers / non-initial PID namespaces refused |
| Safety / archival integrity | No live owner excluded in any candidate observation; inaccessible or ambiguous observation never yields exclusion |
| Privilege / dependency | None added: no privilege, no account change, no native code; `tasklist.exe` is an OS component |
| Deployment / upgrade | Token column `effect_owner_started_at` would carry an opaque OS start identity on Linux (`epoch + ticks µs`) — a semantic change; tokens written by the baseline would be unreadable by the candidate (only matters for tokens open at upgrade; offline maintenance clears them) |
| Implementation / verification | Gate C would implement in the runtime; Gate B proof P1/Proof 2 (f) on all cells with the candidate; V-H persistent hosts for reboot identity |
| **Recommended** | **(A)**, with (i) the token's start field defined as an OS-native, clock-independent start identity per platform, (ii) a supported-namespace policy "initial PID namespace only" on Linux, (iii) adding Linux `boot_id` to the identity in the permanent representation |
| Remaining uncertainty | Windows behaviour under a hostile inaccessible process holding a reused PID (availability); reboot behaviour on persistent hosts |
| **Authority requested** | Approve (A)'s representation change and namespace policy for the Gate B proof baseline (no runtime adoption, no Gate C) |

## D-2 — Migration configuration (GB-IR-02, PREP-010)

| | |
|---|---|
| Governing requirement | Contract E-5 (history authoritative), B-3, §§7.4, 9.2 (SEED atomicity); Proof 1 (e), (h), (o) |
| Demonstrated problem | Flyway 12.4.0 defaults (PostgreSQL transactional lock) write the history row on a second connection in its own transaction; V9005's effect committed without history (SD-11, SD-14) |
| Alternatives investigated | (A) **`flyway.postgresql.transactional.lock=false`** (Flyway's supported single-connection path, session advisory lock) + refusal of non-transactional migrations: implemented. (B) `group=true`: rejected (changes commit granularity; not the required boundary). (C) Separate migration ledger or per-migration evidence: rejected without owner approval (contract change). (D) Flyway upgrade: not authorized |
| Supporting evidence | Source/bytecode: history on `getMainConnection()`, migrations on `getMigrationConnection()` = main only when single-connection. sd-16: xmin membership, concurrent migrators, non-transactional refusal, (e)/(h)/(o) under (A) (§12) |
| Contrary evidence / limits | Session advisory lock is held by one connection for the run (a lost connection releases it; the installation fence still serializes maintenance); non-transactional migrations (e.g. `CREATE INDEX CONCURRENTLY`) become unsupported |
| Safety / archival integrity | Effects and history share one commit: an in-doubt step is all-or-none, classifiable by history alone |
| Privilege / dependency | None; same Flyway version |
| Deployment / upgrade | `SchemaMigrator` configuration change (one property) and a migration-authoring rule (transactional migrations only); applies to future migrations; already-applied history unaffected |
| **Recommended** | **(A)** as the governing migration configuration for the Gate B proof baseline, with the non-transactional-migration refusal |
| Remaining uncertainty | Behaviour of the session lock under connection loss mid-run (covered by the fence; not separately exercised) |
| **Authority requested** | Approve (A) for the Gate B prototype baseline and its proof runs (deployment adoption deferred to Gate C) |

## D-3 — Linux maintenance exclusion (GB-IR-03, PREP-011 1)

| | |
|---|---|
| Governing requirement | Contract §6.4 M-2 ("disable and mask"), M-4, X-3 (exact restoration); accepted installer layout (`deploy/linux/install.sh`) |
| Demonstrated problem | `systemctl mask` cannot mask a unit file installed in `/etc/systemd/system` (SD-14) |
| Alternatives investigated | (A) **Vendor layout**: units in `/usr/local/lib/systemd/system` (local-software unit path; `/etc` keeps precedence for administrator overrides), native mask works. (B) **Drop-in on the accepted layout**: `zz-gas-maintenance-exclusion.conf` (`ConditionPathExists` never met + `RefuseManualStart=yes`) + `disable --now`; keeps the installer. (C) Runtime mask (`--runtime`): rejected (`/run` is below `/etc` in precedence; not reboot-persistent) |
| Evidence | sd-16 Proof 1 (g): both candidates with the negative control, manual-start probe while excluded, exact restoration of the recorded fields (§12) |
| Implications | (A): installer and upgrade change (move units from `/etc`; refuse if an administrator edited the `/etc` copy; `systemctl edit --full` would re-create an `/etc` copy and must be refused by M-2). (B): no layout change; departs from the literal "mask"; an administrator drop-in sorting after `zz-` could reset the condition (M-4 verifies `DropInPaths`); reboot persistence unobserved on hosted runners |
| **Recommended** | **(A)** if the owner prefers the contract's native mask unchanged; otherwise (B) with an explicit contract wording change — the builder leans to **(A)** (smallest semantic change, native systemd mechanism) |
| Remaining uncertainty | Reboot persistence (needs an authorized persistent Linux host) |
| **Authority requested** | Select (A) or (B) for the Gate B proof baseline; authorize a reboot-persistence check on the V-H Linux VM when VM work resumes |

## D-4 — (no decision needed) PostgreSQL backend identity (GB-IR-04)

Corrected within the existing privilege boundary under D4-39 E (`pg_stat_get_backend_*`; no role or signalling added).
Listed for completeness; independent verification only.

## D-5 — Windows real-kernel Proof 2 (g) (GB-IR-06, PREP-006)

| | |
|---|---|
| Governing requirement | Contract §12 Proof 2 (g) (stalled copy and stalled rename on local volumes); D4-37 OD-R5 (Windows (b) seam only) |
| Problem | No authorized Windows method to stall a local write or rename in the kernel; (g) on Windows is NOT RUN |
| Alternatives investigated (documentation and source; nothing executed) | (1) **Oplock-break stall**: a second process holds a batch/handle oplock (`FSCTL_REQUEST_OPLOCK`) on the target or its directory; the writer's open/rename blocks in the kernel until the break is acknowledged — real kernel wait, standard user API, but requires P/Invoke (PowerShell `Add-Type`), stalls the open/rename rather than in-flight write-back. (2) Projected File System (ProjFS) provider: optional Windows feature (host change), affects reads/hydration more than writes. (3) Minifilter driver: new driver, rejected. (4) Byte-range locks: writes fail (`ERROR_LOCK_VIOLATION`), they do not stall. (5) VHD with Storage QoS throttling: Hyper-V host feature, not on hosted runners |
| **Recommended** | Authorize a **bounded disposable-runner experiment with (1)** for the stalled-rename half of (g), labelled, with a kernel witness (thread wait state via `Get-Process`/handle state), on Windows hosted cells only; keep the stalled-copy half NOT RUN unless (1) demonstrates a write stall; or accept a scope ruling that Windows (g) stays NOT RUN with conservative refusal |
| **Authority requested** | Either the experiment (new seam scope, no driver, no privilege) or a scope ruling |

## D-6 — AU-6 executable identity policy (GB-IR-07)

| | |
|---|---|
| Governing requirement | D4-37 AU-6 (authorized commits, pinned wrapper/JDK, same binaries across cells, SHA-256 recorded) |
| Finding | Workstation (`3831dc58…`, `94dab4bb…`) and hosted (`3ec9680e…`, `9b9ec112…`) JARs differ only in ZIP NTFS timestamp extra fields set from the build JVM's time zone; content identical; both sets reproduced on the workstation (default zone and `-Duser.timezone=UTC`) |
| Alternatives | (1) recorded workstation identities (requires building in America/New_York or the workstation; hosted cells would need the workstation binaries transported); (2) hosted identities, separately attested; (3) **reproducible build**: pin `-Duser.timezone=UTC` in the AU-6 build so every host reproduces `3ec9680e…`/`9b9ec112…`, with a pre-launch check of the expected digest in every cell |
| **Recommended** | **(3)** — the smallest reliable policy: both prior identity sets stay recorded and explained; the formal expected digests become the UTC set; enforcement fails closed before launch |
| **Authority requested** | Approve (3) and the UTC expected digests for AU-6 |

## D-7 — Hosted dependency bootstrap (GB-IR-10, PREP-001)

| | |
|---|---|
| Problem | Maven Central answers HTTP 429 (rate limiting) to some hosted runners for the pinned Maven 3.9.11 zip (verified sd-19, sd-21); a lost bootstrap removes a cell or, in the legacy job, the whole shakedown matrix; retries cannot overcome a sustained 429 |
| Alternatives | (1) cache the wrapper distribution (and, optionally, `~/.m2/repository`) with the official `actions/cache` action keyed on the pinned SHA-256 — the wrapper still verifies the checksum; (2) `setup-java`'s built-in Maven cache (repository only, not the wrapper distribution); (3) accept occasional lost cells and re-request them |
| **Recommended** | (1): no version, checksum or mirror change; one additional first-party workflow action |
| **Authority requested** | Approve adding `actions/cache` (pinned major version) to the Gate B workflow |

## Additional authority requests

- **Persistent VM verification (when VM work resumes):** V-H 5–6 as planned, plus (i) D-1 reboot identity change
  (Linux `boot_id`, Windows creation time after reboot) and (ii) D-3 reboot persistence of the selected exclusion — no
  PostgreSQL needed for either; requires a scope extension of the V-H VM procedure.
- **Administrative reconciliation:** copy D4-38/D4-39 into the `phase-4` register.
