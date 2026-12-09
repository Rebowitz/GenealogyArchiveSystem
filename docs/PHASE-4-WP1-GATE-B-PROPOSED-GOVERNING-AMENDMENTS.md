# Phase 4 WP1 — Gate B: proposed governing-document amendments — Revision 2 (D4-41F)

**PROPOSED — NOT GOVERNING TEXT.** Nothing here amends the accepted Architecture C contract (Draft 7, `5cfb0b4`),
the Gate B plan (Revision 6, `709da2c`, D4-36) or the `phase-4` decision register. Each item needs a separate owner
approval of this reconciled text, identified by its reviewed digest, and an authorized change to `phase-4`. The
feasibility branch carries the prototype that the wording describes. HARNESS SHAKEDOWN observations are cited only
as such and earn no Gate B credit. AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD.

**Provenance.** Revision 1 (`a059d16`, D4-40 FP-01/D-9) was reviewed in the independent final preparation review
(`docs/PHASE-4-WP1-GATE-B-INDEPENDENT-FINAL-PREPARATION-REVIEW.md`, SHA-256 `3b46ee7f…`, section "Governing amendments
and exact replacements"). D4-41F (owner, 2026-12-09) adopts the reviewer's dispositions and replacement language.
Revision 2 applies them below. Where the reviewer gave replacement text it is reproduced **verbatim** as the proposed
wording, followed by the builder's implementation note. Items accepted as written keep their Revision 1 text
unchanged. **Source:** this file on `phase-4-gate-b-feasibility`. **Targets:**
`docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md` (B), `docs/PHASE-4-WP1-GATE-B-PLAN.md` (C), the readiness
inventory (D), and `docs/PHASE-4-DECISIONS.md` on `phase-4` (A). The approval digest is the SHA-256 of this file at the
commit that the D4-41 report names.

| Item | Independent disposition (adopted by D4-41F) | Remaining verification dependency before governing use |
|---|---|---|
| A | ACCEPT AS WRITTEN | none (administrative; D4-41G authorizes the transcription separately) |
| B-1 | ACCEPT AS WRITTEN | GB-IR-01 closure (Linux context, Windows absence rule, D-8 persistence) |
| B-2 | ACCEPT WITH SPECIFIED REVISION | D4-41 CP-01 Linux corrections independently verified; D-8 reboot schedule |
| B-3 | ACCEPT WITH SPECIFIED REVISION; operational reliance deferred pending FP-02 review | D4-41 CP-01 Windows corrections independently verified |
| B-4 | ACCEPT WITH SPECIFIED REVISION (approval of wording authorizes no reconciliation) | separately authorized procedure (`PHASE-4-WP1-GATE-B-LEGACY-TOKEN-RECONCILIATION-PROCEDURE.md`) |
| B-5 | ACCEPT WITH SPECIFIED REVISION | D4-41 CP-02 exact admission independently verified |
| B-6 | ACCEPT AS WRITTEN | none beyond the retained independent observations |
| B-7 | DEFER PENDING SPECIFIED VERIFICATION | D4-41 CP-03 no-reboot controls verified, then the persistent reboot schedules (Step 9) |
| B-8 | ACCEPT AS WRITTEN | none (identify the dependency inventory as cumulative if used) |
| C | ACCEPT WITH SPECIFIED REVISION | D4-41 CP-05 eligibility verified; CP-06 separate persistent authority verified |
| D | ACCEPT WITH SPECIFIED REVISION | as for the prerequisites it names |

Preserved unchanged by every item below: E-1, E-2, E-5, T-2, T-3, M-2, M-4, X-3, q, OD-R5, OD-R10, AU-5 and AU-7.

## A. Administrative reconciliation of the `phase-4` decision register (D-9)

**Disposition: ACCEPT AS WRITTEN.** Authorise administrative transcription only. Record exact source and target commit provenance and current holds. (D4-41G authorizes this as a separate administrative-only `phase-4` change.)

Copy verbatim from the feasibility branch's `docs/PHASE-4-DECISIONS.md` into `phase-4`'s register, in order, after
D4-37: **D4-38** (2026-12-01), **D4-39** (2026-12-04), **D4-40** (2026-12-07, including the conditional approvals
D-1…D-9). No wording change; each keeps its "recorded on the feasibility branch" provenance line plus a note of the
commit that copies it. Update the CLAUDE.md/AGENTS.md status paragraph accordingly (feasibility branch at the copied
commit; AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD).

## B. Contract amendments

### B-1. Versioned per-OS process identity (contract §5.1, §5.3, §5.4 token fields; P1; Proof 2 (f), (q)) — D-1

**Disposition: ACCEPT AS WRITTEN.** Maintain binding to the designated host, canonical PID match and all other reclaim conditions. Revision 1 text unchanged:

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

**Disposition: ACCEPT WITH SPECIFIED REVISION.** Proposed wording (reviewer's replacement, verbatim):

> “Establish a trusted initial-namespace procfs view, including the actual resolved mounts of process, self and boot identity observations. Refuse stacked, hidden, substituted or ambiguous views unless their effective identity is established. Verify the same context before and after every observation permitting reclaim. Within a boot, only independently established ENOENT of the PID entry proves absence. A different boot is usable only after both trusted boot and unchanged designated host are established.”

Implementation note (feasibility branch, D4-41 CP-01, `gateb/src/gateb/identity/OsProcessIdentity.java`): resolved
`/proc/<own pid>` paths; exactly one `/proc` mount whose parent is the (not overmounted) root mount; refusal of
overmounts on or above every relevant path (including `/proc/sys`); `st_dev` binding of `/proc`, the resolved self
paths, the boot-identity path and the observed `/proc/<pid>` and its `stat` to that mount; the same context fingerprint
(boot, mount id, device, options, machine identity) is re-established after ABSENT, DIFFERENT and ended-boot
decisions; an ended boot also requires an established machine identity (host binding to the installation remains
the caller's check before E-1).

### B-3. Windows authoritative absence and conservative refusal (§5.3) — D-1

**Disposition: ACCEPT WITH SPECIFIED REVISION; operational reliance deferred pending FP-02 review.** Proposed
wording (reviewer's replacement, verbatim):

> “Bind an opened object's creation time and, if applicable, affirmative termination to the same native handle. Otherwise, a successful complete system-wide enumeration covering the designated owner must omit the PID, with independent corroboration and no disagreement. ERROR_INVALID_PARAMETER for a nonzero PID is corroborating only within the verified supported Windows scope. Access denial, incomplete scope, malformed answers and expired observations refuse. E-2 and target-I/O conditions still apply.”

Implementation note (D4-41 CP-01, `WindowsProcessQuery.java`): two complete `EnumProcesses` lists with established
system scope (System process and the helper's own PID present) must omit the PID, corroborated by
`ERROR_INVALID_PARAMETER` on two `OpenProcess` attempts; any listing, access denial, disagreement or scope failure
refuses; creation time and `WaitForSingleObject(h, 0)` termination are read on the same handle; termination is never
inferred from an exit code alone; one end-to-end deadline. Termination is documented by Microsoft to complete only after
pending I/O has completed or been cancelled; E-2 and the target-I/O conditions still apply to every reclaim.

### B-4. Legacy tokens and mixed versions (§5.4, §7) — D-1

**Disposition: ACCEPT WITH SPECIFIED REVISION.** Approval of wording does not authorise a reconciliation execution.
Proposed wording (reviewer's replacement, verbatim):

> “No automatic reclamation of legacy, ambiguous or malformed tokens and no mixed writer versions. An exceptional legacy operation may enter separately authorised offline reconciliation only after persistent producer exclusion, exclusive fence and independently established ended identity and target-I/O quiescence. Resume the existing recovery protocol using exact old-token/interval compare-and-set and durable before/after evidence. Refuse any ambiguity.”

Procedure (proposed, not operative): `docs/PHASE-4-WP1-GATE-B-LEGACY-TOKEN-RECONCILIATION-PROCEDURE.md` (D4-41E).

### B-5. Migration configuration and managed-transaction admission (§7.1 E-3/E-5, §7.4, §9.2 SEED; Proof 1 (e), (h), (o)) — D-2

**Disposition: ACCEPT WITH SPECIFIED REVISION.** Retain configuration values and existing nontransactional and
transaction-control refusal. Proposed wording (reviewer's replacement, verbatim):

> “Before migration, admit the exact approved real resource roots and versioned SQL corpus, with authenticated effective statement bytes and approved typed substitutions. Enforce managed PostgreSQL transactions, supported lexical settings, approved callbacks only and Flyway parser transactionality. Reject out-of-policy inputs and modifications before use. Demonstrate migration effect, history and SEED transaction membership independently.”

Implementation note (D4-41 CP-02): `gateb/sql/APPROVED-MIGRATION-CORPUS.tsv` authenticated by a digest pinned in
reviewed code (`MigrationCorpus`); real-path root binding; exact per-root file sets; effective configuration,
placeholder-context and lexical-setting checks; execution-time byte and checksum re-verification
(`TransactionBoundaryGuard`). Flyway 12.4.0 with `flyway.postgresql.transactional.lock=false` unchanged; no new ledger.

### B-6. Connection loss and the installation fence (§5.6, §6.3, §7.4) — D-2

**Disposition: ACCEPT AS WRITTEN.** Retain independent lock, fence and recovery observations and the procedure for both unknown-COMMIT cases. Revision 1 text unchanged:

Add to §7.4:

> Loss of the migrating database session releases its session advisory lock but **not** the process-held
> installation fence. While the original maintenance process lives it keeps the fence, and a legitimate competing
> maintainer stays excluded. The original process stops, or re-enters through recovery, before any further migration
> or readiness action; the hand-off happens only after the fence's release is verified. A session that holds only the
> database lock (for example a diagnostic Flyway session) never substitutes for the fence. Both a loss before COMMIT
> and a lost acknowledgment after the server COMMIT are classified from history only after the attempting backend is
> confirmed absent (existing rule).

### B-7. Linux unit layout, safe upgrade and exact restoration (§6.4 M-2, M-4; §6.5 X-3; Proof 1 (g)) — D-3

**Disposition: DEFER PENDING SPECIFIED VERIFICATION.** Not proposed for adoption yet. Proposed wording once verified
(reviewer's replacement, verbatim):

> “Serialize layout changes. Capture durably exact effective state, protected files and enablement links before mutation. Resume, rollback and uninstall compare against the exact journal-owned current objects and refuse unexpected administrator changes. Propagate failed steps. Verify exact prescribed state before declaring restored, and preserve pre-existing masks and overrides.”

Verification dependencies: the D4-41 CP-03 no-reboot controls (Proof 1 (g) installer cases, hosted Linux) first, and
then, separately, the persistent reboot schedules (`gateb/vm/README.md` Step 9). Scope note: the journaled transaction
and `--rollback` cover the unit layout and the captured enabled/active state only. The application JAR replaced by the
installer is outside the transaction and is not rolled back. If the governing requirements demand atomic JAR rollback,
that is an owner design decision.

### B-8. Legacy executable identities (AU-6; Proof 1 (a), (k)) — D-6

**Disposition: ACCEPT AS WRITTEN.** Use full source hashes in the operative record, the approved UTC digest mapping and mandatory three-stage verification; historic workstation hashes are preserved separately. The legacy build's second input list is a **cumulative job-local Maven-repository inventory**, not an exact per-build dependency graph, and is so identified if used. Revision 1 text unchanged:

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

**Disposition: ACCEPT WITH SPECIFIED REVISION.** Retain the accepted F-R timing and AU-5/AU-7 scope. Proposed wording
(reviewer's replacement, verbatim):

> “Apply required prerequisites per applicable case and cell. A failed, missing or inconclusive applicable prerequisite prevents dependent formal execution until it is established, with explicit permitted exemptions and NOT RUN reasons. F-O requires one committed settlement of A's older intended Q move of a path now claimed by R, with prefix [A,R]. Windows (g) retains separately attributed real rename and copy; an unmet copy remains NOT RUN. D-8 uses separately recorded persistent authority and grants no proof credit.”

Nomenclature correction (reviewer): the older Q in the F-O cross-operation fixture is **A's intended quarantine move of
a path now claimed by R**, with ordered prefix [A,R]. It is not R's Q entry associated with A's claim, and the ownership
relationship is not reversed. Implementation note: D4-41 CP-05 (`gateb/src/gateb/run/Eligibility.java`) and CP-06
(`gateb/src/gateb/guard/PersistentGuard.java`).

## D. Readiness-inventory prerequisites to add

**Disposition: ACCEPT WITH SPECIFIED REVISION.** Proposed wording (reviewer's replacement, verbatim):

> “Establish effective selected identity in each writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN.”

