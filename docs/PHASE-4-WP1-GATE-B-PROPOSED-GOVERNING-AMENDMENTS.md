# Phase 4 WP1 — Gate B: proposed governing-document amendments (D4-40 FP-01, D-9)

**PROPOSED — NOT GOVERNING TEXT.** Nothing here amends the accepted Architecture C contract (Draft 7, `5cfb0b4`),
the Gate B plan (Revision 6, `709da2c`, D4-36) or the `phase-4` decision register. Each item needs a separate owner
decision and an authorized change to `phase-4`. The feasibility branch carries the prototype that the wording
describes; HARNESS SHAKEDOWN observations are cited only as such and earn no Gate B credit. AU-9 NOT AUTHORIZED; Gate
B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD.

Preserved unchanged by every item below: process E-1 and E-2 (§5.4), migration E-5 (§7.1), T-2 and T-3 (§5.4), M-2,
M-4 and X-3 (§6.4–6.5), Proof 2 (q), OD-R5 (Proof 2 (b) Windows Java seam only), OD-R10 (F-R fixed-rate, all criteria),
AU-5 (OD-5 receipt stand-in, labelled; OD-4 exclusion) and AU-7 (NFS/NAS deferred; conservative route).

## A. Administrative reconciliation of the `phase-4` decision register (D-9)

Copy verbatim from the feasibility branch's `docs/PHASE-4-DECISIONS.md` into `phase-4`'s register, in order, after
D4-37: **D4-38** (2026-12-01), **D4-39** (2026-12-04), **D4-40** (2026-12-07, including the conditional approvals
D-1…D-9). No wording change; each keeps its "recorded on the feasibility branch" provenance line plus a note of the
commit that copies it. Update the CLAUDE.md/AGENTS.md status paragraph accordingly (feasibility branch at the copied
commit; AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD).

## B. Contract amendments

### B-1. Versioned per-OS process identity (contract §5.1, §5.3, §5.4 token fields; P1; Proof 2 (f), (q)) — D-1

Replace the §5.3 "P1 hypothesis" paragraph (Java 21 `ProcessHandle`, `startInstant` through `timestamptz`) with:

> **Process identity (E-1).** The token records a **versioned OS-native identity** of the writer process, never a
> calendar reading of the process start:
> - Linux: `gas-pid/1;linux;boot=<boot id>;pid=<pid>;ticks=<starttime>` — `/proc/sys/kernel/random/boot_id`, the PID in
>   the initial PID namespace, and field 22 of `/proc/<pid>/stat` (clock ticks since boot);
> - Windows: `gas-pid/1;windows;pid=<pid>;created=<FILETIME>` — `GetProcessTimes` on a handle to the opened process.
>
> The canonical text is the only form; parsing is strict. A token without a versioned identity (written before the
> representation), an unsupported version or platform tag, or a malformed identity is never usable for reclamation
> (refuse; availability only). `effect_owner_started_at` is attribution only. The identity is bound to the token's
> modeled host (`effect_owner_host`, V-H); the Linux boot id adds the boot binding.
>
> **Classification.** SAME (the recorded process is observed) and REFUSE (anything not established) refuse. DIFFERENT
> (the PID is observed with another identity) or ABSENT (authoritative absence, or on Linux an ended boot) satisfy
> only the process-identity part of E-1; every other E-1, E-2, fence, transaction, host-binding and target-I/O
> condition still applies.

### B-2. Linux observation context (§5.3) — D-1

> A Linux observer classifies only from a **trusted observation context**, verified before and after any negative
> observation: `/proc/self/ns/pid` is the initial PID namespace; `/proc/self` names the observer's own PID and its
> `NSpid` has exactly that one value; the topmost `/proc` mount is a `proc` filesystem with root `/`, without
> `hidepid` (other than 0/off) or `subset=pid`; nothing is mounted on `/proc/<pid>`, `/proc/self`, `/proc/thread-self` or
> `/proc/sys/kernel`; the boot id is well formed. ABSENT requires `ENOENT` for `/proc/<pid>` itself; any other error,
> an access denial, a malformed `stat` or an untrusted context is REFUSE. Containers and non-initial PID namespaces are
> unsupported (refuse). Out of scope: an adversary with root, who can fabricate any procfs view.

### B-3. Windows authoritative absence and conservative refusal (§5.3) — D-1

> Windows ABSENT requires **both** kernel-authoritative facts: `OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION)` fails
> with `ERROR_INVALID_PARAMETER` (no process object has the PID; an existing process the observer may not open yields
> `ERROR_ACCESS_DENIED`) **and** a complete `EnumProcesses` list (its buffer not filled) omits the PID. A process that is
> opened is SAME or DIFFERENT by its creation time read on that handle; a recorded process that has exited while its
> object is still referenced is ABSENT (exit code `STILL_ACTIVE`/259 is treated as live). Access denial (as across the
> separate service accounts), an incomplete or failed enumeration, disagreement, an unrecognised answer or a missed
> observation deadline is REFUSE. Consequence (availability only): a dead owner's PID reused by a process the
> reclaimer cannot open delays reclamation until that process ends. Separate service accounts are kept; no debug
> privilege, broker, driver or native dependency (the observation uses the OS's own PowerShell 5.1 P/Invoke).

### B-4. Legacy tokens and mixed versions (§5.4, §7) — D-1

> Tokens written before the versioned identity are refused by the adopted classifier (never reinterpreted). A writer
> that cannot record the versioned identity does not acquire. A mixed-version installation is not a supported
> runtime state: the offline upgrade boundary (§6) excludes every former writer before the new representation is
> used. *Owner decision required:* whether the offline procedure may clear refused legacy tokens of excluded writers
> (an existing maintenance authority, not yet specified for tokens; no new authority is introduced by this proposal).

### B-5. Migration configuration and managed-transaction admission (§7.1 E-3/E-5, §7.4, §9.2 SEED; Proof 1 (e), (h), (o)) — D-2

Add to §7.1 after E-3:

> **E-3a (configuration).** Flyway runs with `flyway.postgresql.transactional.lock=false` (the supported
> single-connection path: each migration and its history row commit in one transaction on one connection; the lock is
> a session advisory lock), `mixed=false`, `group=false`, `executeInTransaction=true`, SQL callback scripts skipped and
> no callback other than the transaction-boundary guard.
> **E-3b (admission, before anything is applied).** Only versioned SQL migrations in the approved locations are
> admitted; any other file there (repeatable, undo, callback, `.conf`) refuses. Every script is lexed (comments,
> strings, quoted identifiers and dollar quotes removed) and refused when a statement controls transactions (`BEGIN`,
> `START`, `COMMIT`, `END`, `ROLLBACK`, `ABORT`, `SAVEPOINT`, `RELEASE`, `PREPARE TRANSACTION`, `SET TRANSACTION`,
> `SET SESSION CHARACTERISTICS`), calls a procedure (`CALL`), cannot run in a transaction block (`VACUUM`,
> `CONCURRENTLY`, `CREATE/DROP DATABASE|TABLESPACE`, `ALTER SYSTEM`), or carries a Flyway directive or psql
> meta-command. Atomicity of each migration, its history row and the SEED is verified by transaction membership
> (`xmin`) from a fresh session, not inferred from the shared connection.

### B-6. Connection loss and the installation fence (§5.6, §6.3, §7.4) — D-2

Add to §7.4:

> Loss of the migrating database session releases its session advisory lock but **not** the process-held
> installation fence. While the original maintenance process lives it keeps the fence, and a legitimate competing
> maintainer stays excluded. The original process stops, or re-enters through recovery, before any further migration
> or readiness action; the hand-off happens only after the fence's release is verified. A session that holds only the
> database lock (for example a diagnostic Flyway session) never substitutes for the fence. Both a loss before COMMIT
> and a lost acknowledgment after the server COMMIT are classified from history only after the attempting backend is
> confirmed absent (existing rule).

### B-7. Linux unit layout, safe upgrade and exact restoration (§6.4 M-2, M-4; §6.5 X-3; Proof 1 (g)) — D-3

> **Supported layout.** Application-supplied units are installed in `/usr/local/lib/systemd/system`;
> `/etc/systemd/system` is reserved for administrator drop-ins and for the native mask M-2 creates.
> **Upgrade from the former layout.** Before any change the installer inspects both directories; a unit file is moved
> only when byte-identical to a known application version (rendered with the installation's paths), `root:root 0644`
> and a regular file; anything else is refused with nothing changed. The captured state (unit file state, active
> state, restart policy, fragment, drop-ins, enablement links, backup and digest) is journaled once; each step is
> journaled and idempotent; an interrupted run resumes or rolls back exactly; the effective fragment (or a preserved
> mask) is verified after `daemon-reload`; the captured enabled/active state is restored and verified (never a generic
> enable-and-start). Administrator drop-ins and existing masks are preserved.
> **M-2/X-3 (d).** M-2 refuses before any change for a unit still in the former layout. The recorded configuration
> includes the effective fragment, drop-ins and the unit file's owner and mode; X-3 (d) also restores the recorded
> active state (start only if it was active and not masked) and verifies it. Windows restoration is unchanged.

### B-8. Legacy executable identities (AU-6; Proof 1 (a), (k)) — D-6

> AU-6 legacy JARs are built with the build JVM's time zone pinned to UTC. The approved identities are
> `genealogy-archive-phase3-accepted-c494d6a.jar` from `c494d6ac…` SHA-256
> `3ec9680e9061944a4c349e7e2ecf9c9de0977f48f41f2ac287e034856ae172a4` and `genealogy-archive-phase4-legacy-9eb66ea.jar`
> from `9eb66ea8…` SHA-256 `9b9ec11227cfbb077a766667368e1d093b25c0fda46318755a9f6e6e74533f31`. The approved digest is
> required at build completion, after transfer and immediately before every launch; a missing, mismatched or swapped
> artifact is a failed prerequisite (dependent cases NOT RUN, nothing launched). The historical workstation digests
> (`3831dc58…`, `94dab4bb…`) remain recorded and are not approved for launch. The build records the JDK, Maven
> distribution, wrapper and properties digests, the source tree and archive digests and every resolved plugin and
> dependency input.

## C. Plan (Revision 6) amendments

| Section | Proposed change |
|---|---|
| §5.1 P1 | Hypothesis restated for the adopted mechanism (B-1…B-3). Points 1–6 assess it; the Java baseline is a labelled diagnostic. Add point 7 (negative controls: non-initial PID namespace, hidepid, procfs overmount, legacy/unsupported/malformed tokens, observation deadline) and point 8 (observation races around exit, bracketed by the OS oracle). Point 4 becomes the identity round trip through the token column. |
| §5.6 Proof 1 | Add (e) connection loss before COMMIT and lost acknowledgment after server COMMIT with the installation fence (B-6); the admission controls of B-5; and the Linux installer schedules (fresh install, former-layout upgrade, refusals, interruption with resume and rollback, preserved masks and drop-ins). |
| §5.7 Proof 2 | (f) and (q) on the adopted identity; (p) adds the exact-backend fresh observation and the query-failure control; Windows (g): the stalled rename by the bounded D-5 oplock experiment (labelled), the stalled copy NOT RUN until a mechanism exists; OD-R5 unchanged. |
| §5.8 F-O | Cross-operation repair: the hard gates (first-attempt live-owner contention attributed to the owner's PID and identity; no prohibited write in the window; row-version and filesystem-watch witnesses; confirmed owner exit; one committed settlement attributed to [A, R], R's quarantine entry and A's claim). |
| §4.4 / §9 prerequisites | Verified Maven distribution (D-7: official `actions/cache` at `0057852b…`, distribution archive only, SHA-256 before extraction); AU-6 approved digests (B-8); the adopted Linux layout installed (B-7). |
| §7 dependency stops | Implemented as written (FAIL or INVALID in a prerequisite stops every dependent case on the cell, NOT RUN with the reason). |
| V-H / VM | Persistent schedules of D-8 (`gateb/vm/README.md` Steps 8–9): identity across reboot (unchanged host, changed boot, old tokens never SAME, PID reuse after reboot) and Linux exclusion and exact restoration across reboot, with interruption points. Still separately authorized. |

## D. Readiness-inventory prerequisites to add

- A verified Maven distribution in every job (cold, warm and corrupt-cache refusal observed).
- The approved AU-6 digests verified after transfer in each cell.
- The adopted identity mechanism in effect in every subject (each subject reports `identity=os-native`; a mismatch is
  INVALID).
- The adopted Flyway configuration with the admission gate in every migration path.
- On Linux cells, the vendor unit layout for every installed service.
- Persistent (VM) obligations recorded separately and not inferred from hosted observations.
