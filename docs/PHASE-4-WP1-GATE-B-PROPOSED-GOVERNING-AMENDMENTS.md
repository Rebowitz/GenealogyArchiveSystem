# Phase 4 WP1 — Gate B: proposed governing-document amendments — Revision 3 (D4-42F)

**PROPOSED — NOT GOVERNING TEXT.** Nothing here amends the accepted Architecture C contract (Draft 7, `5cfb0b4`),
the Gate B plan (Revision 6, `709da2c`, D4-36) or the `phase-4` decision register. Each item needs a separate owner
approval of this reconciled text, identified by its reviewed digest, and an authorized change to `phase-4`. The
feasibility branch carries the prototype that the wording describes. HARNESS SHAKEDOWN observations are cited only
as such and earn no Gate B credit. AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD.

**Provenance (Revision 3).**
- **Revision 2 source.** This file at `phase-4-gate-b-feasibility`, SHA-256
  `6e7202c861cd8d38a7f1aa67f717e4e3145e18466f5abde7519b6f2e85f318c4`. The builder re-verified the digest on
  2026-12-10 before editing, and it equals the digest reproduced in the independent D4-41 corrective work review
  (`docs/PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`, section "CP-07 · Administrative reconciliation
  and amendments Revision 2").
- **Revision 3 basis.** D4-42F (owner, 2026-12-09) accepts the independent Revision 2 dispositions and directs this
  Revision 3. The owner's D4-42 continuation of 2026-12-10 directs that the digest, provenance and targets be recorded,
  with no adoption.
- **Method.** Where the review gives required language, it is reproduced **verbatim** as that item's proposed wording,
  followed by the builder's implementation note (the D4-42 corrections that bear on it). Items the review accepts as
  written keep their Revision 2 text.
- **Revision 1 history** (unchanged): `a059d16`, D4-40 FP-01/D-9, reviewed in
  `docs/PHASE-4-WP1-GATE-B-INDEPENDENT-FINAL-PREPARATION-REVIEW.md`.
- **Targets** (unchanged): `docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md` (B), `docs/PHASE-4-WP1-GATE-B-PLAN.md`
  (C), the readiness inventory (D), and `docs/PHASE-4-DECISIONS.md` on `phase-4` (A).
- **Approval digest.** The SHA-256 of this Revision 3 file at the commit the D4-42 consolidated report names.

**No adoption.** Revision 3 is a proposal only. No item is adopted, transcribed or applied to a governing document.

| Item | Independent disposition of Revision 2 (accepted by D4-42F) | Remaining verification dependency before governing use |
|---|---|---|
| A | ACCEPT AS WRITTEN (executed by administrative commit `59a1bb4`) | none; provenance and holds preserved |
| B-1 | ACCEPT AS WRITTEN | none beyond the retained binding to the installation host/PID |
| B-2 | ACCEPT AS WRITTEN for the supported scope | persistent repeatability (D-8 reboot schedule; persistent preparation, NOT AUTHORIZED) |
| B-3 | ACCEPT WITH SPECIFIED REVISION | D4-42 FC-01 trusted native executable and lifecycle independently verified |
| B-4 | ACCEPT AS WRITTEN as a proposal | separately authorized procedure; independent backend and I/O evidence (D4-42G) |
| B-5 | ACCEPT WITH SPECIFIED REVISION | D4-42 FC-02 authenticated execution resources independently verified |
| B-6 | ACCEPT AS WRITTEN | none beyond the retained independent observations |
| B-7 | DEFER PENDING PERSISTENT VERIFICATION | reboot and interrupted-restore schedules (persistent; NOT AUTHORIZED) |
| B-8 | ACCEPT AS WRITTEN | none (cumulative-input inventory qualification kept) |
| C | ACCEPT WITH SPECIFIED REVISION | D4-41 CP-05 eligibility; persistent authority (D4-42 FC-05) independently verified |
| D | ACCEPT WITH SPECIFIED REVISION | as for the prerequisites it names, including the D4-42B/GAS-P4-021 Windows staging chain |

Preserved unchanged by every item below: E-1, E-2, E-5, T-2, T-3, M-2, M-4, X-3, q, OD-R5, OD-R10, AU-5 and AU-7.

## A. Administrative reconciliation of the `phase-4` decision register (D-9)

**Disposition (Revision 2 review): ACCEPT AS WRITTEN.** “Reconciliation executed by the named administrative commit. Preserve provenance and holds.” Executed at `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` (D4-41G) from source `a9870d1e1b9938ff6cdc507162ad81074fb2ae22`; D4-41 and D4-42 remain on the feasibility branch. Historical Revision 1/2 text, retained for provenance:

Copy verbatim from the feasibility branch's `docs/PHASE-4-DECISIONS.md` into `phase-4`'s register, in order, after
D4-37: **D4-38** (2026-12-01), **D4-39** (2026-12-04), **D4-40** (2026-12-07, including the conditional approvals
D-1…D-9). No wording change; each keeps its "recorded on the feasibility branch" provenance line plus a note of the
commit that copies it. Update the CLAUDE.md/AGENTS.md status paragraph accordingly (feasibility branch at the copied
commit; AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD).

## B. Contract amendments

### B-1. Versioned per-OS process identity (contract §5.1, §5.3, §5.4 token fields; P1; Proof 2 (f), (q)) — D-1

**Disposition (Revision 2 review): ACCEPT AS WRITTEN.** “Retain canonical per-OS versioned identity and binding to the installation host/PID.” Text unchanged:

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

**Disposition (Revision 2 review): ACCEPT AS WRITTEN for the supported scope.** “Keep trusted initial PID namespace and
resolved observation context. Persistent repeatability remains required.” Revision 2 wording unchanged:

> “Establish a trusted initial-namespace procfs view, including the actual resolved mounts of process, self and boot identity observations. Refuse stacked, hidden, substituted or ambiguous views unless their effective identity is established. Verify the same context before and after every observation permitting reclaim. Within a boot, only independently established ENOENT of the PID entry proves absence. A different boot is usable only after both trusted boot and unchanged designated host are established.”

Implementation note (feasibility branch, D4-41 CP-01, `gateb/src/gateb/identity/OsProcessIdentity.java`): resolved
`/proc/<own pid>` paths; exactly one `/proc` mount whose parent is the (not overmounted) root mount; refusal of
overmounts on or above every relevant path (including `/proc/sys`); `st_dev` binding of `/proc`, the resolved self
paths, the boot-identity path and the observed `/proc/<pid>` and its `stat` to that mount; the same context fingerprint
(boot, mount id, device, options, machine identity) is re-established after ABSENT, DIFFERENT and ended-boot
decisions; an ended boot also requires an established machine identity (host binding to the installation remains
the caller's check before E-1). D4-42 FC-03 adds the exact native identity layout and dedicated changed-descriptor and
replacement controls (`2de5a41`).

### B-3. Windows authoritative absence and conservative refusal (§5.3) — D-1

**Disposition (Revision 2 review): ACCEPT WITH SPECIFIED REVISION.** Proposed wording (required language,
verbatim):

> “Complete supported-host system enumeration supplies a negative observation. Error codes corroborate it. Bind observations and affirmative termination to the trusted native executable and validated process object. Refuse on any disagreement or unestablished observation context.”

Keep E-2 and no debug authority (review condition).

Implementation note:
- **D4-41 CP-01** (`WindowsProcessQuery.java`) is unchanged:
  - two complete `EnumProcesses` lists with established system scope must omit the PID, corroborated by
    `ERROR_INVALID_PARAMETER` on two `OpenProcess` attempts;
  - creation time and `WaitForSingleObject(h, 0)` termination are read on the same handle.
- **D4-42 FC-01** (`2490bd6`, `e0e6784`):
  - JVM-side pre-launch admission of the system PowerShell (`WindowsExecutableAdmission`): consistent
    `SystemRoot`/`windir`, a 64-bit non-WOW64 JVM, a link-free path, a trusted ancestor chain and a fingerprint
    re-checked after launch;
  - an allowlisted environment;
  - a bounded helper lifecycle (`HelperChannel`);
  - a non-absolute candidate is refused on any platform.
- Termination completes only after pending I/O has completed or been cancelled. E-2 and the target-I/O conditions still
  apply.

### B-4. Legacy tokens and mixed versions (§5.4, §7) — D-1

**Disposition (Revision 2 review): ACCEPT AS WRITTEN as a proposal.** “Any eventual one-operation action also requires
independent backend and I/O evidence and its own owner authorization.” Approval of wording authorises no reconciliation
execution. Revision 2 wording unchanged:

> “No automatic reclamation of legacy, ambiguous or malformed tokens and no mixed writer versions. An exceptional legacy operation may enter separately authorised offline reconciliation only after persistent producer exclusion, exclusive fence and independently established ended identity and target-I/O quiescence. Resume the existing recovery protocol using exact old-token/interval compare-and-set and durable before/after evidence. Refuse any ambiguity.”

Procedure (proposed, not operative): `docs/PHASE-4-WP1-GATE-B-LEGACY-TOKEN-RECONCILIATION-PROCEDURE.md` (D4-41E),
updated for D4-42G: it requires independent backend identity and target-I/O quiescence evidence even after an ended
boot, with no automatic or operative clearing.

### B-5. Migration configuration and managed-transaction admission (§7.1 E-3/E-5, §7.4, §9.2 SEED; Proof 1 (e), (h), (o)) — D-2

**Disposition (Revision 2 review): ACCEPT WITH SPECIFIED REVISION.** Retain configuration values and the existing
nontransactional and transaction-control refusal. Proposed wording (required language, verbatim):

> “Execute only authenticated approved corpus bytes and effective inputs under an immutable or enforceably protected execution source. Verify identity of the resources consumed by the parser and executor.”

Revision 2 wording, retained as the admission requirement it completes:

> “Before migration, admit the exact approved real resource roots and versioned SQL corpus, with authenticated effective statement bytes and approved typed substitutions. Enforce managed PostgreSQL transactions, supported lexical settings, approved callbacks only and Flyway parser transactionality. Reject out-of-policy inputs and modifications before use. Demonstrate migration effect, history and SEED transaction membership independently.”

Implementation note:
- **D4-41 CP-02:** `gateb/sql/APPROVED-MIGRATION-CORPUS.tsv`, authenticated by a digest pinned in reviewed code
  (`MigrationCorpus`).
- **D4-42 FC-02** (`16d4193`):
  - admission captures an immutable in-memory snapshot of exactly the authenticated bytes;
  - Flyway executes from that snapshot through its public `ResourceProvider` (`gateb/harness/gateb/db/AuthenticatedResources.java`;
    Flyway 12.4.0, no new dependency), so nothing is read from the filesystem or class path after admission;
  - before `migrate`, an execution binding checks: the provider identity; that each resolved migration's physical
    location is the snapshot; its bytes, checksum and versions against admission; and the exact key set;
  - controls cover replacement and addition after admission, and an alternate provider.
- `flyway.postgresql.transactional.lock=false` is unchanged. No new ledger.

### B-6. Connection loss and the installation fence (§5.6, §6.3, §7.4) — D-2

**Disposition (Revision 2 review): ACCEPT AS WRITTEN.** “Preserve distinct fence and advisory lock lifetimes and both unknown-COMMIT outcomes.” Text unchanged:

Add to §7.4:

> Loss of the migrating database session releases its session advisory lock but **not** the process-held
> installation fence. While the original maintenance process lives it keeps the fence, and a legitimate competing
> maintainer stays excluded. The original process stops, or re-enters through recovery, before any further migration
> or readiness action; the hand-off happens only after the fence's release is verified. A session that holds only the
> database lock (for example a diagnostic Flyway session) never substitutes for the fence. Both a loss before COMMIT
> and a lost acknowledgment after the server COMMIT are classified from history only after the attempting backend is
> confirmed absent (existing rule).

### B-7. Linux unit layout, safe upgrade and exact restoration (§6.4 M-2, M-4; §6.5 X-3; Proof 1 (g)) — D-3

**Disposition (Revision 2 review): DEFER PENDING PERSISTENT VERIFICATION** (D4-42F preserves the B-7 persistent
deferral). “SD-31 supports the unit-layout mechanism. Retain the exact restoration and drift conditions and the explicit
unit-layout rollback boundary. Reboot and interrupted restore remain owed.” Not proposed for adoption. Wording once
verified (unchanged):

> “Serialize layout changes. Capture durably exact effective state, protected files and enablement links before mutation. Resume, rollback and uninstall compare against the exact journal-owned current objects and refuse unexpected administrator changes. Propagate failed steps. Verify exact prescribed state before declaring restored, and preserve pre-existing masks and overrides.”

Verification dependencies: the D4-41 CP-03 no-reboot controls (Proof 1 (g) installer cases, hosted Linux) first, and
then, separately, the persistent reboot schedules (`gateb/vm/README.md` Step 9). Scope note: the journaled transaction
and `--rollback` cover the unit layout and the captured enabled/active state only. The application JAR replaced by the
installer is outside the transaction and is not rolled back. If the governing requirements demand atomic JAR rollback,
that is an owner design decision.

### B-8. Legacy executable identities (AU-6; Proof 1 (a), (k)) — D-6

**Disposition (Revision 2 review): ACCEPT AS WRITTEN.** “Maintain exact AU-6 UTC map, both historical digests and the cumulative-input inventory qualification.” The legacy build's second input list is a **cumulative job-local Maven-repository inventory**, not an exact per-build dependency graph, and is so identified if used. Revision 1 text unchanged:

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

**Disposition (Revision 2 review): ACCEPT WITH SPECIFIED REVISION.** Retain the accepted F-R timing and AU-5/AU-7
scope. Proposed wording (required language, verbatim):

> “Apply case- and cell-specific established prerequisites. Bind persistent observations to the dedicated authorization. Preserve separate real Windows rename/copy schedules. A sustained lack of a copy witness remains NOT RUN or INCONCLUSIVE with a reason.”

Preserve the corrected older Q and ordered claimant wording (review condition). Revision 2 wording retained for those
details:

> “Apply required prerequisites per applicable case and cell. A failed, missing or inconclusive applicable prerequisite prevents dependent formal execution until it is established, with explicit permitted exemptions and NOT RUN reasons. F-O requires one committed settlement of A's older intended Q move of a path now claimed by R, with prefix [A,R]. Windows (g) retains separately attributed real rename and copy; an unmet copy remains NOT RUN. D-8 uses separately recorded persistent authority and grants no proof credit.”

Nomenclature correction (reviewer): the older Q in the F-O cross-operation fixture is **A's intended quarantine move of
a path now claimed by R**, with ordered prefix [A,R]. It is not R's Q entry associated with A's claim, and the ownership
relationship is not reversed. Implementation note: D4-41 CP-05 (`gateb/src/gateb/run/Eligibility.java`) and CP-06
(`gateb/src/gateb/guard/PersistentGuard.java`). D4-42 FC-05 (`ebd8d59`) binds persistent observations to the
dedicated authorization through an independent owner digest channel, executable binding and two stages. FC-07
(`3440979`) makes the persistent Windows procedure checkpoint-free.

## D. Readiness-inventory prerequisites to add

**Disposition (Revision 2 review): ACCEPT WITH SPECIFIED REVISION.** Proposed wording (required language, verbatim):

> “Before execution verify applicable prerequisite evidence, selected identity, actual approved migration execution bytes, supported Windows staging chain, exact ordinary regression matrix and admitted persistent configuration. No broadened authority follows from successful shakedowns.”

Revision 2 wording, retained for its enumerated prerequisites:

> “Establish effective selected identity in each writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN.”

Implementation note (D4-42):
- **Supported Windows staging chain:** D4-42B and GAS-P4-021 (`d1926ea`). Windows schedules run under the exact ADR-0010
  identities `NT SERVICE\GenealogyArchiveWeb` and `NT SERVICE\GenealogyArchiveWorker`, with protected installation-local
  ProgramData placement and placement controls. See `docs/PHASE-4-WP1-GATE-B-WINDOWS-SCHEDULE-IDENTITY-INVENTORY.md`.
- **Actual approved migration execution bytes:** FC-02.
- **Admitted persistent configuration:** FC-05 and FC-07.
- **Exact ordinary regression matrix:** the final ordinary CI on the D4-42 head, including both Windows native-service
  cells (D4-42E).

Each of these is BUILDER-CORRECTED pending independent review. None is adopted.
