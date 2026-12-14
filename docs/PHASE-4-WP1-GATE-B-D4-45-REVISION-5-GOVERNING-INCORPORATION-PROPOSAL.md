# D4-45 · Revision 5 governing incorporation proposal

**For separate owner approval under D4-45N–P. No governing edit or publication.** Apply once, documentation only, to published phase-4 `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`. The approved payload is Revision 5 at `86b77f91cc8b471fe7d26560073a40b81357e0db`, 43,197 bytes, SHA-256 `024fcafc5fefe0dce65184e382f55a41206466a4e38702a9fc94be77524591a6`. In the instructions below, **Contract** means `docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`, **Plan** means `docs/PHASE-4-WP1-GATE-B-PLAN.md`. Quoted approved payload is reproduced for insertion without its presentation blockquote markers.

## Placement decision

Use a mixed approach. The contract and plan retain their normative requirements at the operative sections. Put only D's stable execution prerequisites in a small governing supplement, referenced from Plan §10. Put B-3's annotation and C applicability in the plan where they qualify evidence. Copying the feasibility readiness inventory would import mutable results and duplicate its accountability. Placing all D in §10 would work but would crowd the authority section with a second operational checklist. The supplement has one purpose and no moving status claims. The owner must approve the exact placement and consequential edits below as a package before a governing builder acts.

## A · Administrative reconciliation

No edit. The administrative reconciliation is already recorded at `59a1bb4`. Preserve the decision and provenance.

## B-1 · Versioned process identity

**Contract §5.3**, replace the complete P1 hypothesis block beginning `**P1 hypothesis** **[G2-C7]:` and ending `automatic.` before §5.4. This is the approved substantive Rev 5 replacement.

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

**Contract §5.1 Writer definition**, replace the bullet beginning `- **Writer:** a process instance` through `its process is.` with this consequential wording:

> - **Writer:** a process instance on the designated host, attributed by a random `process_instance_id` and bound to that host by its canonical versioned OS-native process identity (§5.3). A thread is not a writer; its process is.

**Contract §5.3 evidence table**, replace the first cell of the row beginning `W1's process is gone on the designated host` with `The same-host native process observation establishes ABSENT or DIFFERENT under §5.3.` Replace its middle cell with `**Process-identity part of E-1 only** [UNPROVED: Proof 2]`. Replace its explanatory cell with `All other E-1, E-2, fence, host, transaction and target-I/O conditions still apply.` Replace the first cell beginning `The process start time cannot be read` with `The required native identity or observation context is not established, including access or query errors and ambiguous absence.` Keep that row's No disposition and explanation. These align the table with the approved classification.

**Contract §5.4 Fields**, replace the bullet `- \`effect_owner_started_at\` (OS start, in a representation that round-trips exactly per P1);` with the two bullets below. Immediately after the fields list insert the following paragraph. Field naming and legacy compatibility wording require explicit D4-45P approval. This names the already approved identity datum and does not authorize schema change at Gate B.

> - `effect_owner_started_at` (process-start attribution only);
> - `effect_owner_process_id` (canonical versioned OS-native process identity per §5.3);

> For a newly written token the host, PID, process identity and interval are set and cleared together with its other fields. The identity's PID and platform must agree with the token and its admitted host context. An existing token without the versioned field remains legacy. Preserve its attribution and refuse automatic reclamation under §5.3 and §5.4. The complete attributable token and interval remain the exact compare-and-set subject.

**Plan §5.1**, replace the Hypothesis, Prerequisites, Test points, Evidence and Pass table cells that name ProcessHandle/startInstant/timestamptz as identity requirements. Preserve the Environment, Fail and Invalid cells and the existing approved lifecycle schedules. Consequential payload, in row order:

| Row | Exact proposed cell |
|---|---|
| Hypothesis | Under the actual service accounts on both platforms, the admitted native observation classifies the recorded process as SAME, DIFFERENT, ABSENT or REFUSE under contract §5.3. |
| Prerequisites | Harness launcher (§4.5), installed service accounts, and a test-only token carrying the canonical versioned identity and modeled host binding. |
| Test points | Observe same, cross-account and elevated processes as applicable. Distinguish authoritative absence from access or query error. Verify exact round trip of the canonical identity, repeat observations across the scheduled time window and clock step, and label real and simulated PID reuse separately. Apply the native Linux context and Windows observer lifecycle conditions of contract §5.3. |
| Evidence | Record independent OS facts, effective observer identity and context, the stored and re-read canonical identity, and the resulting classification. |
| Pass | Every applicable observation is correctly classified or conservatively refuses. No live recorded process is classified ABSENT or DIFFERENT. |

Additional consequential identity replacements at the published baseline:

| Exact governing anchor | Exact replacement |
|---|---|
| Contract line 450, bullet beginning “**E-1 not established** (process present, start time unreadable” | `- **E-1 not established** (recorded process observed SAME, native observation REFUSE, another host, own JVM active) ⇒ refuse.` |
| Contract line 602, T-d setup sentence “W1's PID is present with the same start time.” | “W1's recorded native process identity is observed SAME on the designated host.” |
| Contract §10.2, Process identity row `instance UUID, PID, OS start time` in the middle cell | `Attribution instance UUID and canonical versioned OS-native process identity bound to the designated host` |
| Plan §4.5, complete Launch bullet ending “alongside the Java \`ProcessHandle\` value.” | “**Launch.** Every subject process is launched by a harness parent that records PID, OS account, command line, and independently established OS-native identity and host context. Compare the independent observations with the admitted process mechanism under contract §5.3.” |
| Plan §4.5, Exit confirmation bullet last sentence “Never by \`ProcessHandle\` alone where P1 is the subject.” | “The P1 mechanism under test cannot serve as its own exit oracle.” |

## B-2 · Linux observation context

Contract §5.3 insert directly after the Windows observation paragraph introduced by B-3, before §5.4, as **Linux process observation (E-1, Linux)**. Approved substantive payload. D-8 remains outstanding.

> “Establish a trusted initial-namespace procfs view, including the actual resolved mounts of process, self and boot identity observations. Refuse stacked, hidden, substituted or ambiguous views unless their effective identity is established. Verify the same context before and after every observation permitting reclaim. Within a boot, only independently established ENOENT of the PID entry proves absence. A different boot is usable only after both trusted boot and unchanged designated host are established.”

## B-3 · Windows authoritative absence and readiness

Contract §5.3 insert directly after the B-1 versioned identity replacement and before B-2. Approved substantive text, dependent on B-1.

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

The B-3 readiness annotation is the following separate paragraph in **Plan §5.1**, immediately after the P1 table, before §5.2. Its scope is the documented hosted result and outstanding obligations.

> Hosted Windows observer retirement and reuse are independently supported on the applicable W16 executable by request sd-20261211-38, run 48729493224, attempts 1 and 2. Preserve prelaunch executable and parent-chain trust, attributable helper retirement before reuse, and conservative refusal whenever identity, visibility, settlement or retirement is indeterminate. Persistent D-8 host and boot identity and formal schedules require their own evidence.

## B-4 · Legacy tokens and mixed versions

Contract §5.4 insert immediately after the B-1 field/legacy paragraph and before **Connection labels are diagnostic only**. Insert this exact cross-reference at end of §7 before §8: “Legacy-token eligibility and exceptional offline reconciliation are governed by §5.4. This contract supplies no operation-specific authority.” Keep the feasibility procedure nonoperative and outside governing incorporation. The payload is approved substantive language, and the cross-reference aligns its use.

> “No automatic reclamation of legacy, ambiguous or malformed tokens and no mixed writer versions. An exceptional legacy operation may enter separately authorised offline reconciliation only after persistent producer exclusion, exclusive fence and independently established ended identity and target-I/O quiescence. Resume the existing recovery protocol using exact old-token/interval compare-and-set and durable before/after evidence. Refuse any ambiguity.”

## B-5 · Authenticated migration inputs

Contract §7.1 insert first paragraph below after the final E-3/E-5 requirements, before §7.2. Contract §7.4 insert the second paragraph immediately after the §7.4 heading, before existing steps. Contract §9.2 append within SEED: “The approved-input and transaction admission requirements of §7.1 and §7.4 apply to SEED.” In Plan §5.6 append to Proof 1 common prerequisites: “For (e), (h) and (o), verify applicable resource and transaction admission under contract §7.1 and §7.4, including SEED under §9.2.” These cross-references do not relax exact committed readback or unknown outcomes.

> “Execute only authenticated approved corpus bytes and effective inputs under an immutable or enforceably protected execution source. Verify identity of the resources consumed by the parser and executor.”
> “Before migration, admit the exact approved real resource roots and versioned SQL corpus, with authenticated effective statement bytes and approved typed substitutions. Enforce managed PostgreSQL transactions, supported lexical settings, approved callbacks only and Flyway parser transactionality. Reject out-of-policy inputs and modifications before use. Demonstrate migration effect, history and SEED transaction membership independently.”

## B-6 · Session loss and local installation fence

Append to Contract §7.4 before the next same-level section. At the end of Contract §5.6 and §6.3 append: “For migrating-session loss and verified hand-off of the process-held fence, see §7.4.” Approved substantive payload with editorial cross-references.

> Loss of the migrating database session releases its session advisory lock but **not** the process-held
> installation fence. While the original maintenance process lives it keeps the fence, and a legitimate competing
> maintainer stays excluded. The original process stops, or re-enters through recovery, before any further migration
> or readiness action; the hand-off happens only after the fence's release is verified. A session that holds only the
> database lock (for example a diagnostic Flyway session) never substitutes for the fence. Both a loss before COMMIT
> and a lost acknowledgment after the server COMMIT are classified from history only after the attempting backend is
> confirmed absent (existing rule).

## B-7 · Deferred

No governing incorporation. Preserve D-8 and the separate Linux persistent reboot, interruption, exact restoration and B-7 prerequisites. Do not import the deferred payload as adopted text.

## B-8 · AU-6 legacy executable provenance

Plan §10 append below the authorization table, before C-4, under **AU-6 artifact identity and admission**. Contract §7.7 append “Legacy executable identity and verification are specified by Gate B plan §10 (AU-6).” Plan §5.6 Proof 1 (a), (k) append to their shared notes “Applicable legacy artifact launches require the AU-6 checks in §10.” Keep older digests as historical provenance. Approved payload:

> AU-6 legacy JARs are built with the build JVM's time zone pinned to UTC. The approved identities are
> `genealogy-archive-phase3-accepted-c494d6a.jar` from `c494d6ac…` SHA-256
> `3ec9680e9061944a4c349e7e2ecf9c9de0977f48f41f2ac287e034856ae172a4` and `genealogy-archive-phase4-legacy-9eb66ea.jar`
> from `9eb66ea8…` SHA-256 `9b9ec11227cfbb077a766667368e1d093b25c0fda46318755a9f6e6e74533f31`. The approved digest is
> required at build completion, after transfer and immediately before every launch; a missing, mismatched or swapped
> artifact is a failed prerequisite (dependent cases NOT RUN, nothing launched). The historical workstation digests
> (`3831dc58…`, `94dab4bb…`) remain recorded and are not approved for launch. The build records the JDK, Maven
> distribution, wrapper and properties digests, the source tree and archive digests and every resolved plugin and
> dependency input.

## C-1 · Per-case, per-cell eligibility

Plan §7 replace the complete **Dependency stops.** paragraph through “No replacement mechanism is built to unblock them.” Retain ordered prerequisites, AU-5, AU-7, OD-R5 and OD-R10. Approved replacement:

> **Eligibility (case and cell).** Each item's prerequisites (V-H, V-R, P1, P2 and F-T as listed above) apply per
> applicable case **and per cell**. Dependent formal execution on a cell requires every applicable prerequisite to be
> an established PASS **on that cell**, in the same execution, at the tested commit. A failed, missing, inconclusive,
> NOT RUN or invalid applicable prerequisite prevents dependent formal execution on that cell. Each such dependent case
> is recorded NOT RUN with the prerequisite and the reason. Exemptions are only those explicitly approved and listed
> with their scope (platform-scope exemptions and AU-7 deferrals). None is inferred from an absent record. No prior
> evidence is admitted for formal use unless the owner approves it by name. A shakedown case filter can never be
> present in a formal run, and a formal run that finds one refuses. Independent items continue. No replacement
> mechanism is built to unblock a dependency.

## C-2 · Evidence and outcome categories

Plan §4.6 append before §4.7. Keep all existing outcomes and reasons. Approved addition:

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

## C-3 · Proof 2 (g)

Plan §5.7 replace the row beginning `| (g) | Storage completion | Stalled copy and rename; reconnection after termination` with the row below. The published baseline has no standalone Windows (g) note. Insert the approved Windows block directly after the case table and before §5.8. Preserve independent Proof 2(b) OD-R5 scope and established OD-R10 timing requirements.

| (g) | Storage completion | Linux/NAS: stalled copy and rename, reconnection after termination. Windows: separate real rename and real stalled copy schedules below. | Linux/NAS: as P3. Windows: as below. | Linux/NAS: as P3. Windows: apply §4.6 and the requirements below. | As P3. |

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

## C-4 · Named persistent authority and clone/rebuild

Plan §10 append before the next same-level heading, after AU-6 addition. Preserve all separate holds, explicit AU-9, AU-7, and proof credit rules.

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

Add at the end of Plan §5.9 F-O subsection, before F-T: “The cross-operation case requires one committed settlement of A's older intended Q move of a path now claimed by R, with ordered prefix [A,R].” This aligns the retained Revision 2/3 nomenclature. Keep the full approved applicability paragraph at the end of Plan §7 immediately after C-1:

> The targeted hosted W16 observation satisfies the remaining applicable hosted Windows lifecycle preparation condition. Actual Windows stalled-copy calibration and native rename remain separate schedule obligations, with each result classified under its own timing, identity and settlement contract. Persistent admission, recording, resume, export and cleanup require separate named authority and attributable results. V-H(6) requires an admitted clone with verified source lineage and distinct guest OS identity. A rebuild may be reported separately under its own schedule. Formal proof eligibility requires the published executable and its applicable dependencies, preserved adverse attempts, and the accepted gate and authorization conditions.

## D · Proposed new governing supplement

**Exact filename:** `docs/PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`. In Plan §10 after C-4 add: “Apply the [Gate B execution prerequisites](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) before the applicable named activity.” Immediately after the Contract §12 opening heading add: “Gate B feasibility execution prerequisites are specified by Gate B plan §10 and its execution-prerequisites supplement.” The owner approves these links and the following complete file content:

---

# Phase 4 WP1 Gate B execution prerequisites

This supplement governs readiness for the applicable stages in the [Gate B plan](PHASE-4-WP1-GATE-B-PLAN.md#10-owner-decisions-and-authorizations-required-before-execution). The [Architecture C boundary contract](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) and accepted ADRs define system behavior, and the Plan defines schedules and authorization. Apply these requirements with those documents. Any conflict or unclear applicability stops the affected activity for owner clarification. This supplement grants no authority and contains no assertion of actual execution or proof credit.

**Execution prerequisites.** Before any formal Gate B execution, and before any persistent operation where
indicated, each of the following is verified and recorded for the exact commit to be executed. A prerequisite that
is not verified is recorded NOT RUN with its reason, and the dependent execution does not start. A successful
shakedown, ordinary CI run or synthetic control does not satisfy a prerequisite unless the prerequisite names it,
and none broadens authority.

1. **Admitted installer ownership (Windows).** Every installation-controlled object the installer creates
   (DataDir, its missing ancestors and every security-relevant child, including staging) is owned by
   Administrators with its complete protected descriptor set at creation. This is verified natively after creation,
   not inferred from a command's success. Existing customer directories and shared ancestors are observed and never
   re-owned. Existing objects the services would refuse are refused before anything is created. The completed tree
   is admitted under the services' own runtime rule, and both ADR-0010 services are observed operating on it
   (upload and staging; worker stop, kill, restart and recovery) on both Windows cells.
2. **Final applicable Windows lifecycle observations.** On each Windows cell, the final observer lifecycle (observer
   identity and account, OS-confirmed retirement before service-identity reuse, affirmative termination) and one
   dependent identity/staging contention schedule were observed at the executable commit, or at a commit with no
   intervening change to those mechanisms.
3. **Successful guarded extraction.** On both operating systems, the guarded preparation compiled and verified the
   Gate B code and ran its self-checks from a Maven distribution:
   - whose archive bytes were authenticated against the approved SHA-256 before extraction;
   - which was extracted by an approved mechanism that rejects unsafe, duplicate, colliding, linked, malformed or
     truncated members into a fresh private destination;
   - whose extracted layout was verified against the admitted archive.

   No external extraction utility is assumed present.
4. **Actual authenticated migration resources.** Migration executes only the authenticated approved corpus bytes
   and effective inputs, from the immutable admitted snapshot, with execution binding verified before `migrate`.
5. **Exact ordinary regression.** The complete ordinary matrix passed at the executable commit with zero failures,
   errors or skips:
   - Linux and Windows, PostgreSQL 16 and 18;
   - the recorded unit and integration counts;
   - packaged smoke;
   - real Linux systemd and Windows WinSW services.

   Every change in counts is explained.
6. **End-to-end authorized medium, guest and execution binding (persistent operations only).** A persistent
   operation starts only when all of the following hold:
   - the host admitted the exact owner-approved record bytes against the owner's digest through the admitted GitHub
     client;
   - the authority medium carries exactly those bytes and a descriptor binding record, generation, stage, guest,
     enrolled machine, digest and expiry;
   - the medium was attached by an attributable, ledgered host action to the identified VM;
   - the guest admitted exactly one matching medium;
   - the executing classes, scripts, JDK and configuration match the record at the point of use;
   - export and cleanup verify that chain before acting.

   Synthetic controls of this chain are not actual host/guest admission. Each actual admission is a separately
   authorized persistent operation.
7. **Retained prerequisites (Revision 2, unchanged):** "Establish effective selected identity in each
   writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but
   scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved
   migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and
   independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN."
8. **Protected application directories, strict resource admission and persistent evidence binding (D4-44 §50).**
   Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation.

Record future readiness results, adverse attempts and applicable exact commits in the separately maintained feasibility evidence records. Do not change this supplement when an observation changes. Changes to requirements require a governing owner decision. B-7, D-8, AU-7, separate persistent authorities, implementation-transfer holds, and the AU-9 requirement remain applicable as recorded in the Plan and owner decisions.

---

After separate approval, verify the exact governing baseline, anchors and diff, and publish only the approved documentation as one reviewed action. Stop on anchor disagreement, perceived substantive change, or conflict with current governing content. Preserve the Revision 5 proposal as provenance. No existing governing or operational status changes through this companion report.

