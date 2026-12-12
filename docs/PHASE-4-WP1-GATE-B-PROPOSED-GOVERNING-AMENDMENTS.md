# Phase 4 WP1 — Gate B: proposed governing-document amendments — Revision 5 (D4-44 CP-05)

**PROPOSED — NOT ADOPTED. NOT GOVERNING TEXT.** Nothing here amends the accepted Architecture C contract (Draft 7, `5cfb0b4`), the
Gate B plan (Revision 6, `709da2c`, D4-36), the approved specifications or the `phase-4` decision register. Each item
needs a separate owner approval of this text, identified by its reviewed digest, and an authorized change to
`phase-4`. No wording here authorizes implementation or execution, retroactively or otherwise. HARNESS SHAKEDOWN
observations are cited only as such, earn no Gate B credit and broaden no authority.

| Status | Value |
|---|---|
| AU-9 | NOT AUTHORIZED |
| Gate B | UNACCEPTED |
| Gate C | NOT AUTHORIZED |
| WP2 | HOLD |

**Provenance (Revision 5).**
- **Revision 4 source.**
  - This file at `phase-4-gate-b-feasibility`, prepared by `aca3b0f4e7974096e52226f87ea7a6c6181566f3` (D4-43 CP-06).
  - SHA-256 `f2671ee95628801e051f52cdb25ecc456c60f2e5c1e9368ba5fe06ef61fc26c2`, 35,077 bytes. The builder re-verified
    both on 2026-12-12 before editing; they equal the D4-44 §46 expected identity.
  - Revision 4 stays retrievable unchanged as `git show aca3b0f:docs/PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md`.
- **Revision 5 basis.** D4-44 (owner-approved D4-44A–J, 2026-12-12), CP-05 §46–§51: the owner's individual amendment
  decisions (§47) and the exact owner-approved texts of §48 (B-3 readiness annotation), §49 (C applicability paragraph)
  and §50 (D added readiness requirement), reproduced without paraphrase. These decisions approve proposal content for
  Revision 5 preparation only; they do not establish satisfaction of any outstanding execution requirement.
- **Changed sections (Revision 4 → Revision 5).** Only:
  - the title and the status line (PROPOSED — NOT ADOPTED);
  - this provenance block;
  - the new sections "Owner decisions (D4-44 §47)" and "Status distinctions (D4-44 §51)";
  - B-3: the implementation note's readiness annotation is replaced by the §48 text;
  - C: the §49 applicability paragraph is added after the disposition, replacing Revision 4's C applicability notes;
  - D: item 8 (the §50 text) is added to the proposed text, and the builder status notes are updated to Revision 5.

  Every other section, including all proposed wording of A, B-1, B-2, B-4–B-8 and C-1–C-4, is byte-for-byte that of
  Revision 4.
- **Revision 4 provenance (retained unchanged below).**
- **Revision 3 source.**
  - This file at `phase-4-gate-b-feasibility`, last changed by `f64cb3c` (D4-42 FC-08).
  - SHA-256 `4609ca10991917b09bb62a0a29a654f8f350447346ab487746316413c1f7d509`, 19,811 bytes.
  - The builder re-verified the digest on 2026-12-11 before editing. It equals the digest reproduced in the independent
    D4-42 review (`docs/PHASE-4-WP1-GATE-B-D4-42-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`, "FC-08 · Records, Revision 3
    and legacy procedure").
  - Revision 3 stays retrievable unchanged as `git show f64cb3c:docs/PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md`.
- **Revision 4 basis.** D4-43G (owner-approved, recorded on the feasibility branch) directs:
  - record the D4-42 independent amendment dispositions;
  - prepare complete exact replacement wording for B-3, C and D;
  - defer substantive adoption and B-7;
  - keep the legacy-token procedure nonoperative.
- **Method.**
  - Items the D4-42 review accepts keep their Revision 3 proposed wording unchanged. Only the disposition line is
    updated.
  - B-3, C and D carry **complete proposed replacement text** with exact target sections. The quoted text is the
    proposal; notes outside the quotes are not proposed governing text.
- **Earlier history** (unchanged):
  - Revision 2: SHA-256 `6e7202c8…18c4` (`364db4e`);
  - Revision 1: `a059d16`.
- **Targets:**
  - `docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md` (B);
  - `docs/PHASE-4-WP1-GATE-B-PLAN.md` (C);
  - `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md` (D);
  - `docs/PHASE-4-DECISIONS.md` on `phase-4` (A, executed).
- **Approval digest.** The SHA-256 of this Revision 4 file at the commit the D4-43 consolidated report names.

**No adoption.** Revision 5, like Revision 4, is a proposal only. No item is adopted, transcribed or applied to a governing document.
A successful shakedown, ordinary CI run or synthetic control does not satisfy an adoption prerequisite unless the
prerequisite names it, and none broadens authority.

## Owner decisions (D4-44 §47)

Recorded from the D4-44 assignment (owner-approved 2026-12-12). They approve proposal content for this revision; they
are not formal governing adoption and do not satisfy any execution requirement.

| Item | Owner decision (D4-44 §47) |
|---|---|
| A | Approve the completed administrative reconciliation and preservation of provenance and holds. |
| B-1 | Approve the proposed versioned PID and host-binding language. |
| B-2 | Approve the supported Linux observation-context rule. D-8 actual host and boot observation remains outstanding. |
| B-3 | Approve the substantive authoritative-absence, executable prelaunch trust and conservative-refusal language. The stale readiness annotation is replaced by the exact §48 wording (see B-3). |
| B-4 | Approve only the offline, single-operation proposal. Automatic legacy and mixed-version refusal is preserved. Separate operation-specific authority is required. |
| B-5 | Approve authenticated immutable migration snapshots, exact effective inputs and managed transactionality. |
| B-6 | Approve distinct publication-fence and advisory-lock lifetimes and fresh committed-state classification. |
| B-7 | **DEFER adoption.** Attributable, separately authorized Linux persistent reboot, interruption and exact restoration evidence is required. Unit-layout-only rollback scope is preserved. |
| B-8 | Approve UTC identities and three-stage verification with the existing historical digests. |
| C | Approve with the exact replacement applicability paragraph of §49 (see C). |
| D | Approve with the exact added readiness requirement of §50 (see D, item 8). |

**Remaining adoption prerequisites (Revision 5).** Formal incorporation of any item into the contract, the plan, the
approved specifications, the readiness inventory or a governing branch needs a separate owner authorization naming
this revision's digest. Execution requirements stay outstanding as listed in the D4-42 dispositions table below and in
D items 1–8; in particular D-8, B-7's persistent evidence, the actual Windows stalled copy and native rename, V-H(5)
and V-H(6), and every actual persistent admission, recording, resume, export and cleanup.

## Status distinctions (D4-44 §51)

| Category | Meaning in this document | Items now in it |
|---|---|---|
| Approved proposal wording | Text the owner approved for Revision 5 preparation (§47–§50) | A, B-1–B-6, B-8, C, D; B-7 deferred |
| Formal governing adoption | Incorporation into a governing document under separate authorization | **none** |
| Implemented preparation | Feasibility-branch mechanisms built by the builder | e.g. D4-44 CP-01 AppDir admission, CP-02 schedule and retention binding, CP-03 strict resource admission (builder-corrected, awaiting independent review) |
| Independently accepted preparation | Mechanisms an independent review accepted at preparation level | as listed in "Accepted mechanisms" below and in the D4-43 review |
| Actual persistent evidence | Results of separately authorized persistent operations | **none** (no persistent operation is authorized) |
| Formal proof evidence | Gate B formal execution results | **none** (AU-9 NOT AUTHORIZED; Gate B UNACCEPTED) |

Preserved unchanged: E-1, E-2, E-5, T-2, T-3, M-2, M-4, X-3, q, OD-R5, OD-R10, AU-5 and AU-7; B-7 deferment.

## Accepted mechanisms versus proposed governing language

| Kind | Meaning | Items |
|---|---|---|
| **Independently accepted technical mechanism** (D4-42 review) | The feasibility-branch prototype behaviour the review accepted, at preparation level. It is a basis for governing consideration, not governing text. | versioned PID/host binding (B-1); supported Linux observation context (B-2); authenticated immutable Flyway snapshot, exact inputs, managed transactionality (B-5); distinct fence and advisory-lock lifetimes and fresh classification (B-6); UTC executable identities and three-stage verification (B-8); the case- and cell-specific prerequisite dispatcher and formal-mode refusal (C) |
| **Accepted with a verification condition** | The mechanism is accepted, but a named observation is still owed. | B-3 (final applicable W16 lifecycle) |
| **Proposed governing language** | The quoted text below. Adoption needs the owner's approval of this revision's digest and the prerequisites listed. | every item |
| **Deferred** | Not proposed for adoption. | B-7 (persistent reboot, interruption and exact restoration) |

## Dispositions (D4-42 independent review, recorded by D4-43G) and remaining adoption prerequisites

| Item | Independent disposition (D4-42) | Remaining adoption prerequisites (none is satisfied by this document) |
|---|---|---|
| A | Accept completed administrative reconciliation; preserve provenance and holds | none (executed `59a1bb4`); holds preserved |
| B-1 | Accept versioned PID/host binding | owner approval of the wording |
| B-2 | Accept supported Linux observation context; D-8 pending | owner approval; **D-8 persistent host and boot identity** (persistent, NOT AUTHORIZED) |
| B-3 | Accept with verification conditions | owner approval; **independent acceptance of the final applicable W16 observer lifecycle** (D4-43 CP-03 request `sd-20261211-38`; builder observation only until reviewed) |
| B-4 | Accept the offline one-operation proposal only; automatic legacy and mixed-version refusal kept | owner approval of the wording; any execution needs its own named authority, independent backend and I/O evidence and second-operator or owner signoff (not authorized) |
| B-5 | Accept authenticated immutable snapshot, exact effective inputs, managed transactionality | owner approval |
| B-6 | Accept distinct fence and advisory-lock lifetimes and fresh committed-state classification | owner approval |
| B-7 | **DEFER** pending authorized persistent reboot, interruption and exact restoration evidence; unit-layout-only scope | persistent schedules (NOT AUTHORIZED); not proposed for adoption |
| B-8 | Accept UTC identities and three-stage verification, preserving historical digests | owner approval |
| C | Prepare complete wording (eligibility, attributable final Windows lifecycle, separate real copy/rename, separate persistent authority, distinct clone/rebuild) | owner approval; independent review of the D4-43 W16 observation; Windows real stalled copy remains NOT RUN until a separately authorized calibration; persistent authority remains PREPARED — NOT EXECUTED |
| D | Prepare complete wording (installer ownership, final Windows lifecycle, guarded extraction, authenticated migration resources, exact ordinary regression, end-to-end medium/guest/execution binding) | owner approval; independent review of D4-43 CP-01/CP-02/CP-04; final ordinary CI and guarded preparation on the D4-43 head (builder-observed only); end-to-end medium binding is **synthetic only**: actual host/guest admission requires separately authorized persistent operations |

Preserved unchanged by every item:
- E-1, E-2, E-5, T-2, T-3, M-2, M-4, X-3, q, OD-R5, OD-R10, AU-5 and AU-7;
- the actual Windows copy and rename requirements;
- the applicable persistent obligations;
- case- and cell-specific prerequisite enforcement;
- no broadened authority from successful shakedowns.

## A. Administrative reconciliation of the `phase-4` decision register (D-9)

**Disposition (D4-42 review): accept completed administrative reconciliation; preserve provenance and existing holds.** (Revision 2 review: ACCEPT AS WRITTEN.) “Reconciliation executed by the named administrative commit. Preserve provenance and holds.” Executed at `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` (D4-41G) from source `a9870d1e1b9938ff6cdc507162ad81074fb2ae22`; D4-41 and D4-42 remain on the feasibility branch. Historical Revision 1/2 text, retained for provenance:

Copy verbatim from the feasibility branch's `docs/PHASE-4-DECISIONS.md` into `phase-4`'s register, in order, after
D4-37: **D4-38** (2026-12-01), **D4-39** (2026-12-04), **D4-40** (2026-12-07, including the conditional approvals
D-1…D-9). No wording change; each keeps its "recorded on the feasibility branch" provenance line plus a note of the
commit that copies it. Update the CLAUDE.md/AGENTS.md status paragraph accordingly (feasibility branch at the copied
commit; AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD).

## B. Contract amendments

### B-1. Versioned per-OS process identity (contract §5.1, §5.3, §5.4 token fields; P1; Proof 2 (f), (q)) — D-1

**Disposition (D4-42 review): accept versioned PID/host binding.** (Revision 2 review: ACCEPT AS WRITTEN.) “Retain canonical per-OS versioned identity and binding to the installation host/PID.” Text unchanged:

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

**Disposition (D4-42 review): accept supported Linux observation context; D-8 remains pending.** (Revision 2 review: ACCEPT AS WRITTEN for the supported scope.) “Keep trusted initial PID namespace and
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

### B-3. Windows authoritative absence, executable trust and conservative refusal (§5.3) — D-1

**Disposition (D4-42 review): ACCEPT WITH VERIFICATION CONDITIONS.** Specify protected pre-launch executable trust,
same-handle observation, complete enumeration scope, observation deadline versus retirement and conservative refusal;
verify the final W16 observer reuse.

**Target.** Contract §5.3 "Evidence of exclusion". Insert the following as a new paragraph, "**Windows process
observation (E-1, Windows)**", immediately after the "P1 hypothesis" paragraph (as replaced by B-1). It supersedes the
Revision 3 B-3 sentence. Complete proposed text:

> **Windows process observation (E-1, Windows).** On Windows, a reclaimer establishes the state of the recorded
> process only through an observation that meets all of the following. An observation that does not meet one of them
> establishes nothing, and the reclaim refuses (availability only; never absence).
>
> 1. **Protected pre-launch executable trust.** Before any native observation helper is started, the reclaimer admits
>    the exact executable it will launch:
>    - a 64-bit, non-WOW64 execution context;
>    - `SystemRoot` and `windir` consistent with the operating system's own Windows directory;
>    - an absolute, link-free path of ordinary components, with no reparse point and no look-alike root;
>    - every directory from the volume root to the executable, and the executable itself, owned and protected by
>      SYSTEM, Administrators or TrustedInstaller, with no replacement right for any other principal.
>
>    The helper starts with an allow-listed environment. The image actually started is re-verified after launch. That
>    check corroborates the pre-launch decision; it cannot undo an execution, so the supported safety model requires
>    the Windows directory and executable chain to remain under independently protected operating-system
>    administration from validation through launch. A non-absolute or unadmitted candidate is refused on every
>    platform.
> 2. **Same-handle observation.** The recorded identity (`gas-pid/1;windows;pid=<pid>;created=<FILETIME>`) is compared
>    with the creation time read through `GetProcessTimes` on a handle opened to that PID. Liveness is read on the
>    **same** handle (`WaitForSingleObject(handle, 0)`). An observation that combines values from different handles
>    or different opens is not an observation.
> 3. **Complete enumeration scope.** A negative observation (ABSENT) requires both:
>    - two complete system process enumerations with established system scope (the enumeration completed, its size
>      is consistent, and it includes the observer and system processes) that both omit the PID;
>    - corroboration by `ERROR_INVALID_PARAMETER` on two `OpenProcess` attempts.
>
>    A partial, failed or inconsistent enumeration, an access error or any other error code is REFUSE, never ABSENT.
> 4. **Observation deadline versus retirement.** An observation must return within its deadline. Lock wait, request
>    write and response are inside that deadline. Native helper startup and retirement are asynchronous and are not
>    extended into it. A timed-out or failed helper is retired:
>    - its output is never delivered to a later request;
>    - its identity is not reused while retirement is pending;
>    - a channel whose retirement has not completed is unavailable (REFUSE), not reused.
>
>    An observer launched under a service identity is confirmed gone by the operating system (exit confirmed, or its
>    registration retired and its absence confirmed) **before** that service identity is used again.
> 5. **Affirmative termination.** Where the protocol requires termination of the recorded process, termination is
>    requested and confirmed on the validated process object (the same admitted handle) after its pending I/O has
>    completed or been cancelled. Service-manager status, a returned stop call or a lost session is not confirmation.
> 6. **Conservative refusal.** Any disagreement between observations, any unestablished observation context (an
>    unadmitted executable, an inconsistent system root, an incomplete enumeration, a deadline or retirement failure,
>    a malformed or unsupported identity) is REFUSE. No debug privilege is used or required. E-2 and every target-I/O
>    condition still apply after a usable ABSENT or DIFFERENT.

Implementation note (feasibility branch; not proposed text):
- D4-41 CP-01 `WindowsProcessQuery.java`.
- D4-42 FC-01 `WindowsExecutableAdmission`, `HelperChannel`, `HelperLifecycleCheck` (`2490bd6`, `e0e6784`).
- GAS-P4-027 `Launcher.finish` (`c44950c`/`50041fd`).
- W18 final lifecycle observed in `sd-20261210-37`.

Readiness annotation (D4-44 §48; owner-approved exact text; replaces Revision 4's stale W16 annotation):

> Hosted Windows observer retirement and reuse are independently supported on the applicable W16 executable by request sd-20261211-38, run 48729493224, attempts 1 and 2. Preserve prelaunch executable and parent-chain trust, attributable helper retirement before reuse, and conservative refusal whenever identity, visibility, settlement or retirement is indeterminate. Persistent D-8 host and boot identity and formal schedules require their own evidence.

### B-4. Legacy tokens and mixed versions (§5.4, §7) — D-1

**Disposition (D4-42 review): accept the offline one-operation reconciliation proposal only; automatic legacy and mixed-version refusal maintained.** (Revision 2 review: ACCEPT AS WRITTEN as a proposal.) “Any eventual one-operation action also requires
independent backend and I/O evidence and its own owner authorization.” Approval of wording authorises no reconciliation
execution. Revision 2 wording unchanged:

> “No automatic reclamation of legacy, ambiguous or malformed tokens and no mixed writer versions. An exceptional legacy operation may enter separately authorised offline reconciliation only after persistent producer exclusion, exclusive fence and independently established ended identity and target-I/O quiescence. Resume the existing recovery protocol using exact old-token/interval compare-and-set and durable before/after evidence. Refuse any ambiguity.”

Procedure (proposed, not operative): `docs/PHASE-4-WP1-GATE-B-LEGACY-TOKEN-RECONCILIATION-PROCEDURE.md` (D4-41E),
updated for D4-42G: it requires independent backend identity and target-I/O quiescence evidence even after an ended
boot, with no automatic or operative clearing.

### B-5. Migration configuration and managed-transaction admission (§7.1 E-3/E-5, §7.4, §9.2 SEED; Proof 1 (e), (h), (o)) — D-2

**Disposition (D4-42 review): accept authenticated immutable snapshot, exact approved effective inputs and managed transactionality for governing consideration.** (Revision 2 review: ACCEPT WITH SPECIFIED REVISION.) Retain configuration values and the existing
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

**Disposition (D4-42 review): accept distinct process fence and database advisory-lock lifetimes and fresh committed-state classification.** (Revision 2 review: ACCEPT AS WRITTEN.) “Preserve distinct fence and advisory lock lifetimes and both unknown-COMMIT outcomes.” Text unchanged:

Add to §7.4:

> Loss of the migrating database session releases its session advisory lock but **not** the process-held
> installation fence. While the original maintenance process lives it keeps the fence, and a legitimate competing
> maintainer stays excluded. The original process stops, or re-enters through recovery, before any further migration
> or readiness action; the hand-off happens only after the fence's release is verified. A session that holds only the
> database lock (for example a diagnostic Flyway session) never substitutes for the fence. Both a loss before COMMIT
> and a lost acknowledgment after the server COMMIT are classified from history only after the attempting backend is
> confirmed absent (existing rule).

### B-7. Linux unit layout, safe upgrade and exact restoration (§6.4 M-2, M-4; §6.5 X-3; Proof 1 (g)) — D-3

**Disposition (D4-42 review): DEFER** pending separately authorized persistent reboot, interruption and exact
restoration evidence; the unit-layout-only rollback boundary stands (D4-43G). “SD-31 supports the unit-layout mechanism. Retain the exact restoration and drift conditions and the explicit
unit-layout rollback boundary. Reboot and interrupted restore remain owed.” Not proposed for adoption. Wording once
verified (unchanged):

> “Serialize layout changes. Capture durably exact effective state, protected files and enablement links before mutation. Resume, rollback and uninstall compare against the exact journal-owned current objects and refuse unexpected administrator changes. Propagate failed steps. Verify exact prescribed state before declaring restored, and preserve pre-existing masks and overrides.”

Verification dependencies: the D4-41 CP-03 no-reboot controls (Proof 1 (g) installer cases, hosted Linux) first, and
then, separately, the persistent reboot schedules (`gateb/vm/README.md` Step 9). Scope note: the journaled transaction
and `--rollback` cover the unit layout and the captured enabled/active state only. The application JAR replaced by the
installer is outside the transaction and is not rolled back. If the governing requirements demand atomic JAR rollback,
that is an owner design decision.

### B-8. Legacy executable identities (AU-6; Proof 1 (a), (k)) — D-6

**Disposition (D4-42 review): accept UTC executable identities and three-stage verification, preserving historical digests.** (Revision 2 review: ACCEPT AS WRITTEN.) “Maintain exact AU-6 UTC map, both historical digests and the cumulative-input inventory qualification.” The legacy build's second input list is a **cumulative job-local Maven-repository inventory**, not an exact per-build dependency graph, and is so identified if used. Revision 1 text unchanged:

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

**Disposition (D4-42 review): ACCEPT WITH SPECIFIED REVISION.**
- Record explicitly: the W16 eligibility/attribution gap, the Windows real copy and the separate persistent authority.
- Clone and rebuild are distinct.
- Retain the accepted F-R timing, AU-5/AU-7 scope and the corrected older-Q and ordered-claimant wording.

**Applicability (D4-44 §49; owner-approved exact text; replaces Revision 4's C applicability notes, including the
W16 review condition in the dispositions table).**

> The targeted hosted W16 observation satisfies the remaining applicable hosted Windows lifecycle preparation condition. Actual Windows stalled-copy calibration and native rename remain separate schedule obligations, with each result classified under its own timing, identity and settlement contract. Persistent admission, recording, resume, export and cleanup require separate named authority and attributable results. V-H(6) requires an admitted clone with verified source lineage and distinct guest OS identity. A rebuild may be reported separately under its own schedule. Formal proof eligibility requires the published executable and its applicable dependencies, preserved adverse attempts, and the accepted gate and authorization conditions.

Complete proposed text, by target section:

**C-1. Target: plan §7 "Execution order and dependencies", replace the paragraph "Dependency stops." with:**

> **Eligibility (case and cell).** Each item's prerequisites (V-H, V-R, P1, P2 and F-T as listed above) apply per
> applicable case **and per cell**. Dependent formal execution on a cell requires every applicable prerequisite to be
> an established PASS **on that cell**, in the same execution, at the tested commit. A failed, missing, inconclusive,
> NOT RUN or invalid applicable prerequisite prevents dependent formal execution on that cell. Each such dependent case
> is recorded NOT RUN with the prerequisite and the reason. Exemptions are only those explicitly approved and listed
> with their scope (platform-scope exemptions and AU-7 deferrals). None is inferred from an absent record. No prior
> evidence is admitted for formal use unless the owner approves it by name. A shakedown case filter can never be
> present in a formal run, and a formal run that finds one refuses. Independent items continue. No replacement
> mechanism is built to unblock a dependency.

**C-2. Target: plan §4.6 "Evidence and outcome categories", append:**

> **Attributable final Windows lifecycle observations.** A Windows result that depends on process observation (P1 and
> every E-1 decision of Proof 2, F-O and §12.1) is attributable only when its evidence records, for the tested commit
> and cell:
> - the subject's recorded identity;
> - each observer's identity and the account it ran under (the exact ADR-0010 identities
>   `NT SERVICE\GenealogyArchiveWeb` and `NT SERVICE\GenealogyArchiveWorker` where a service account is required);
> - the lifetime overlap of the subjects that must be live together;
> - the database backend identity where a backend is part of the decision;
> - the observer's retirement, confirmed by the operating system before its service identity is reused;
> - the affirmative termination of any subject the case terminates;
> - the subsequent admission or refusal.
>
> An observation made before the final observer-lifecycle mechanism of the tested commit does not establish that
> mechanism on that cell.

**C-3. Target: plan §5.7 "Proof 2", case (g) row and its Windows note, replace the Windows part with:**

> **Windows (g): separate real rename and copy schedules.** On Windows, (g) has two separately attributed schedules:
> - a **real rename** schedule: a native rename on the product path, observed pending and released;
> - a **real stalled copy** schedule: an attributable pending product write, with file, offset and length, process and
>   thread identity, write start, end and status, observed while the live owner is refused, then a termination request
>   during the pending write, affirmative termination, the post-release bytes and namespace, and recovery.
>
> Neither substitutes for the other. Slow throughput, buffering, an artificial user-mode delay or an isolated native
> unbuffered write is not a pending product-path observation. Until a real stalled copy is observed, the copy schedule
> remains NOT RUN, or INCONCLUSIVE with a reason, and (g) on Windows is not passed. OD-R5 applies only as approved to
> Windows Proof 2(b).

**C-4. Target: plan §10 "Owner decisions and authorizations required before execution", append:**

> **Persistent observations are separately authorized.** V-H points (5) and (6), D-8 host and boot identity and the
> persistent Linux restoration schedules run only under a separately recorded, owner-approved persistent-preparation
> authorization for the named operation, stage, generation, guest and execution artifacts. That authorization is
> never AU-9, never a hosted shakedown and never formal Gate B, and its results are never Gate B evidence unless the
> owner separately decides so. A hosted or synthetic observation never satisfies a persistent obligation.
>
> **Clone and rebuild are distinct objectives.**
> - V-H(6) requires a clone that keeps an attributable relationship to source-derived guest state. It needs:
>   - the source's identity observations, recorded before generalization;
>   - the preserved, unchanged source state;
>   - the clone's own identity observations after generalization;
>   - the recorded source-to-clone lineage;
>   - classification of the result as RECORDED MATCHES or RECORDED DIFFERS.
> - A **rebuild** (a new installation) is a new guest with its own enrolment. It serves schedules that need a clean
>   guest. It does **not** satisfy V-H(6).
> - Neither is executed without its own named authorization and a resource admission within the approved limits.

Revision 2/3 wording retained for the details it carries (F-O older Q, ordered claimant), unchanged:

> “Apply required prerequisites per applicable case and cell. A failed, missing or inconclusive applicable prerequisite prevents dependent formal execution until it is established, with explicit permitted exemptions and NOT RUN reasons. F-O requires one committed settlement of A's older intended Q move of a path now claimed by R, with prefix [A,R]. Windows (g) retains separately attributed real rename and copy; an unmet copy remains NOT RUN. D-8 uses separately recorded persistent authority and grants no proof credit.”

The nomenclature correction is unchanged. The older Q in the F-O cross-operation fixture is A's intended quarantine move
of a path now claimed by R, with ordered prefix [A,R].

Implementation note:
- `gateb/src/gateb/run/Eligibility.java` (D4-41 CP-05) and the `ItemRunner` formal-mode refusal.
- Persistent authority: D4-42 FC-05 and D4-43 CP-04, PREPARED — NOT EXECUTED.
- Clone planning: D4-43 CP-05, `docs/PHASE-4-WP1-GATE-B-CHECKPOINT-FREE-WINDOWS-PROCEDURE.md` §3. The Windows clone is
  not feasible within the existing limits; it awaits an owner resource decision.

## D. Readiness-inventory prerequisites to add

**Disposition (D4-42 review): REVISE.** Require admitted installer ownership, final applicable Windows lifecycle
observations, successful guarded extraction, and end-to-end authorized medium, guest and execution binding. D4-43G
adds actual authenticated migration resources and the exact ordinary regression.

**Target.** `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`: a new section, "Execution prerequisites (proposed)",
placed before "Remaining obligations". The text below replaces Revision 3's D wording. Complete proposed text:

> **Execution prerequisites.** Before any formal Gate B execution, and before any persistent operation where
> indicated, each of the following is verified and recorded for the exact commit to be executed. A prerequisite that
> is not verified is recorded NOT RUN with its reason, and the dependent execution does not start. A successful
> shakedown, ordinary CI run or synthetic control does not satisfy a prerequisite unless the prerequisite names it,
> and none broadens authority.
>
> 1. **Admitted installer ownership (Windows).** Every installation-controlled object the installer creates
>    (DataDir, its missing ancestors and every security-relevant child, including staging) is owned by
>    Administrators with its complete protected descriptor set at creation. This is verified natively after creation,
>    not inferred from a command's success. Existing customer directories and shared ancestors are observed and never
>    re-owned. Existing objects the services would refuse are refused before anything is created. The completed tree
>    is admitted under the services' own runtime rule, and both ADR-0010 services are observed operating on it
>    (upload and staging; worker stop, kill, restart and recovery) on both Windows cells.
> 2. **Final applicable Windows lifecycle observations.** On each Windows cell, the final observer lifecycle (observer
>    identity and account, OS-confirmed retirement before service-identity reuse, affirmative termination) and one
>    dependent identity/staging contention schedule were observed at the executable commit, or at a commit with no
>    intervening change to those mechanisms.
> 3. **Successful guarded extraction.** On both operating systems, the guarded preparation compiled and verified the
>    Gate B code and ran its self-checks from a Maven distribution:
>    - whose archive bytes were authenticated against the approved SHA-256 before extraction;
>    - which was extracted by an approved mechanism that rejects unsafe, duplicate, colliding, linked, malformed or
>      truncated members into a fresh private destination;
>    - whose extracted layout was verified against the admitted archive.
>
>    No external extraction utility is assumed present.
> 4. **Actual authenticated migration resources.** Migration executes only the authenticated approved corpus bytes
>    and effective inputs, from the immutable admitted snapshot, with execution binding verified before `migrate`.
> 5. **Exact ordinary regression.** The complete ordinary matrix passed at the executable commit with zero failures,
>    errors or skips:
>    - Linux and Windows, PostgreSQL 16 and 18;
>    - the recorded unit and integration counts;
>    - packaged smoke;
>    - real Linux systemd and Windows WinSW services.
>
>    Every change in counts is explained.
> 6. **End-to-end authorized medium, guest and execution binding (persistent operations only).** A persistent
>    operation starts only when all of the following hold:
>    - the host admitted the exact owner-approved record bytes against the owner's digest through the admitted GitHub
>      client;
>    - the authority medium carries exactly those bytes and a descriptor binding record, generation, stage, guest,
>      enrolled machine, digest and expiry;
>    - the medium was attached by an attributable, ledgered host action to the identified VM;
>    - the guest admitted exactly one matching medium;
>    - the executing classes, scripts, JDK and configuration match the record at the point of use;
>    - export and cleanup verify that chain before acting.
>
>    Synthetic controls of this chain are not actual host/guest admission. Each actual admission is a separately
>    authorized persistent operation.
> 7. **Retained prerequisites (Revision 2, unchanged):** "Establish effective selected identity in each
>    writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but
>    scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved
>    migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and
>    independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN."
> 8. **Protected application directories, strict resource admission and persistent evidence binding (D4-44 §50).**
>    Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation.

Status of the prerequisites at Revision 5 (builder; not proposed text). A preparation mechanism implemented by D4-44
does not remove or satisfy a requirement:
- (1), (3), (5): see the D4-44 consolidated report (ordinary CI and guarded preparation on the D4-44 head).
- (2): hosted W16 and W18 lifecycle preparation as stated in the §48 annotation; persistent D-8 still owed.
- (4): independently accepted (D4-42).
- (6): **synthetic only**, not satisfied. Actual admission is NOT AUTHORIZED.
- (7): unchanged.
- (8): D4-44 CP-01/CP-02/CP-03 implement the preparation mechanisms (builder-corrected, synthetic and hosted CI
  controls only). Not satisfied: actual host, guest, medium and execution admission, schedule freeze, export and
  cleanup are persistent operations NOT AUTHORIZED.

Status of the prerequisites at Revision 4 (builder; not proposed text; retained for provenance):
- (1) and (3): BUILDER-VERIFIED on the D4-43 head (ordinary CI and guarded preparation). Pending independent review.
- (2): W18 at `50041fd`. W16 requested by CP-03; see the report.
- (4): independently accepted (D4-42).
- (5): see the D4-43 consolidated report.
- (6): **synthetic only**, not satisfied. Actual admission is NOT AUTHORIZED.
- (7): unchanged.
