# Phase 4 owner-decision register (People, Dates and Places)

**Status: APPROVED by the owner on 2026-11-15**, for all 30 decisions and open items U-1…U-3, with the choices below. Architecture: [ADR-0012](architecture/ADR-0012-people-dates-places.md), accepted (architectural planning) on 2026-11-15. The approval includes
the applicable architectural refinements in [`PHASE-4-ARCHITECTURAL-CLARIFICATIONS.md`](PHASE-4-ARCHITECTURAL-CLARIFICATIONS.md).
**D4-28 was approved as modified** and **D4-30 as B (deferral)**.
**D4-31** (Phase 4 WP1 architectural direction: Architecture C, Rules C-01…C-12) was approved by the owner on
2026-11-17; see its section below. It is not WP1 implementation authorization or acceptance.
**D4-32** (WP1 Architecture C historical admission: global-first refusal, OD-7) was approved by the owner on
2026-11-18; see its section below. It is not WP1 implementation authorization or acceptance.
**D4-33** (WP1 Architecture C Draft 7: Gate A, architectural contract acceptance) was approved by the owner on
2026-11-18; see its section below. It is not feasibility acceptance (Gate B) or implementation authorization
(Gate C).
**D4-34** (WP1 Architecture C Gate B planning selections: OD-3, OD-6 and OD-8, each Option A) was approved by the
owner on 2026-11-18; see its section below. It selects preferred approaches only. It does not verify their
feasibility, accept Gate B, or authorize proof execution or implementation.
**D4-35** (WP1 Gate B F-R measurement timebase: the test host's monotonic `System.nanoTime()` clock) was approved by
the owner on 2026-11-19; see its section below. It is a measurement-method decision, not a change to Architecture C.
**D4-36** (WP1 Gate B feasibility plan Revision 6 accepted as the governing planning baseline) was approved by the
owner on 2026-11-19; see its section below. It accepts the plan, not Gate B, and executes no proof.
**D4-37** (WP1 Gate B execution preparation: AU-3 to AU-7, AU-10, OD-R5, OD-R10) was approved by the owner on
2026-11-26; see its section below. It authorizes preparation only. AU-9 proof execution is not granted.
**D4-38** (WP1 Gate B preparation continuation and non-evidentiary shakedowns) was approved by the owner on
2026-12-01; **D4-39** (WP1 Gate B consolidated corrective-work authorization after the independent preparation
review) was approved by the owner on 2026-12-04. Both are recorded on branch `phase-4-gate-b-feasibility` only; see
their sections below. Neither accepts Gate B or authorizes AU-9.

Approval of the decisions does **not** authorize implementation. Phase 4 coding still requires a separate owner
instruction. See [`PHASE-4-PLAN.md`](PHASE-4-PLAN.md).

**How to read this register:**
- *Approved decisions* (immediately below) is the governing record.
- The original entries (D4-01…D4-24) and Revisions 1–3 that follow are the **decision trail**, preserved
  unchanged. Where a trail entry says "PROPOSED", "Recommended" or offers alternatives, the approved record
  governs.
- The **⚠** mark flags a choice that affects historical semantics, identity, provenance, uncertainty or security.

---

## Approved decisions (owner, 2026-11-15)

| ID | Chosen | Approved content (including refinements) | Superseded or not chosen |
|---|---|---|---|
| D4-01 | A | The gate is the plan §9.1/§9.1a matrix. Full items pass in Phase 4; Partial and Foundation items pass their Phase 4 part and are re-tested in the named phase. | B (all P, D, L and C tests in full) |
| D4-02 | A | Friendly IDs `P` (5 digits), `PL` (5), `M` (5), `CP` (4). `PR` stays reserved for Property. | B (Person and Place only) |
| D4-03 | A | Person, Place, Mention and Collective Reference are ACTIVE or DELETED (recoverable, restore only; D3-12). **No MERGED_INTO**, because D4-09 is A. | B (purge) |
| D4-04 ⚠ | B + refinements | Historical Date is: `expression` (correctable with history); `interpreted_expression`; `form` (POINT, BEFORE, AFTER, BETWEEN, FROM_TO, FROM, TO, UNKNOWN, NOT_INTERPRETED); per-point year/month/day, `modifier` (EXACT, ABOUT, ESTIMATED, CALCULATED), `uncertain` and `dual_year`; `calendar` (UNSPECIFIED, GREGORIAN, JULIAN); `year_start` (UNSPECIFIED, JANUARY_1, MARCH_25). Validation is per clarifications §2.2. A dual year gives the MARCH_25 reading, and an explicit JANUARY_1 with a dual year is refused. An explicit pre-1582 GREGORIAN is proleptic and noted. Unsupported year-start styles are never mapped. | A (minimal set); the original single date-level `qualifier` column; immutable expression |
| D4-05 ⚠ | A + refinements | An owned `historical_date` table and nullable `archival_record.record_date_id` and `filing_date_id`; the text stays authoritative. Stored bounds are the **calendar-unit envelope** in JDN (`earliest_jdn`, `latest_jdn`; NULL = open). It is computed per date with the Julian and Gregorian algorithms (never a constant offset) and is never moved by modifiers or "?". Phase 7 tolerance is query-time only (clarifications §2.3, §2.6). | B (inline columns); C (defer); the original `earliest_day`/`latest_day`; the withdrawn "at most 13 days" statement |
| D4-06 ⚠ | A + refinements | A deterministic parser only proposes (grammar and refusals per clarifications §2.5). Confirmation records origin, actor, time and `interpreted_expression`. No background, import or migration parsing. The parser always proposes `year_start` UNSPECIFIED. | B (parse on save); C (no parser) |
| D4-07 ⚠ | A + refinements | No vital-event fields. Relationship periods are labelled "period as entered" and never synchronised with Phase 6 Events. Test status is per clarifications §6.2. | B (interim vital dates); C |
| D4-08 ⚠ | A | Phase 4 relationships are researcher-entered and interpretive, ACTIVE or WITHDRAWN. Competing relationships coexist. Phase 5 attaches Evidence and never rewrites them. | B; C |
| D4-09 ⚠ | A + refinements | Persons always coexist. Person-identity proposals are PROPOSED, RESOLVED or REJECTED (**no SUPERSEDED**). RESOLVED changes no data; there is no merge and no stored or inferred transitivity; contradictions are flagged, never blocked (clarifications §3.5). | B (controlled merge); C; the original "SUPERSEDED" state for identity proposals |
| D4-10 | A | `name_as_written` is required and is the authority; optional parts; type; valid-from/to dates; provenance (Record, Citation, Mention, note). | B; C |
| D4-11 | A (+ U-1, U-2) | Seeds are the spec-named values only. Relationship types: the seven listed. Parentage qualifiers are fixed by the specification. Person name types: BIRTH, MARRIED, NICKNAME, VARIANT. **Place types: COUNTY and STATE (JURISDICTIONAL), type optional (U-1). Place-name types: HISTORICAL, CURRENT, VARIANT, as a vocabulary (U-2).** | broader genealogical seed set; no place-type seeds; mandatory place type |
| D4-12 ⚠ | B | A Role-backed Mention (`mention.record_role_id`, wording read from `party_as_written`); free Mentions carry their own wording. Identity flows only through Candidate Resolution. `record_role` is unchanged. No Mentions are created by migration. **Several Mentions per Role are allowed** (D4-16 refinement). | A (`person_id` on Role); C (copied wording) |
| D4-13 ⚠ | A + refinements | Typed nullable candidate FKs, exactly one set. At most one RESOLVED per Mention (partial unique index), and one non-terminal row per (Mention, candidate). States and transitions as in clarifications §3.2–§3.3, enforced by trigger; attribution is set once. Resolving does not close other proposals. SUPERSEDED happens only as part of Resolve to another candidate. Every candidate write bumps the Mention's `row_version`. | B (polymorphic target) |
| D4-14 | A + refinements | `collective_reference` (Role-backed or wording-backed, anchor Mention and phrase, `stated_count` with `count_as_written`), `collective_named_mention`, and `collective_member` (PROPOSED, RESOLVED or REJECTED; several RESOLVED; no SUPERSEDED). The count is not a limit; membership creates nothing else (clarifications §4). | B (wording only) |
| D4-15 | A | Reuse EDIT_RECORDS and MANAGE_VOCABULARIES. Add VIEW_RESTRICTED_PEOPLE (Administrator only). | B (EDIT_PEOPLE_PLACES) |
| D4-16 ⚠ | A + refinements | **Policy S (complete suppression).** NORMAL or RESTRICTED on Person, Mention, Collective Reference and person-identity proposal; Places carry no restriction. The invariant (no NORMAL object targets a RESTRICTED Person, nor a NORMAL collective a RESTRICTED anchor or named Mention) is enforced by service and by deferred commit-time triggers. Hidden equals nonexistent on every path (clarifications §5.2–§5.4). The original text's "no propagation" means **no automatic propagation**; the only cascade is the explicit D4-27 operation. Lifting a restriction never cascades. | B (none until Phase 9); C (per Name and relationship); policy R (redacted placeholders) |
| D4-17 | A | Explicit `living_status` UNKNOWN, LIVING or DECEASED, never inferred. | B |
| D4-18 ⚠ | A + refinements | Jurisdictional units are Places. `place_type` carries a category (LOCALITY, JURISDICTIONAL, OTHER). `jurisdiction_link` is time-bounded, with `jurisdiction_kind` (CIVIL, ECCLESIASTICAL, JUDICIAL, MILITARY, OTHER), `basis` (RECOGNISED, CLAIMED, DISPUTED, UNKNOWN) and provenance. For a jurisdictional Place, "physical Place" means the unit. **No formation link in Phase 4** (D4-30). | B (separate Jurisdiction entity); the Revision 1 "optional `place_derivation_link`" |
| D4-19 | A | No Source-to-jurisdiction link in Phase 4; `jurisdiction_text` stays as written. | B |
| D4-20 | A | `approximate_location` text plus optional latitude and longitude with a precision note. No GIS. | B |
| D4-21 | A | A plain case-insensitive contains lookup over documented Names and Place Names. Alphabetical, no ranking; restricted Persons are excluded before limits. | B |
| D4-22 | A | No sex or gender field in Phase 4. | B |
| D4-23 | A | SIBLING carries no qualifier. | B |
| D4-24 ⚠ | A | "Create Person or Place from this Mention" is a separate, explicit action that records the new object, an initial Name and an attributed RESOLVED decision. | B |
| D4-25 ⚠ | A | An UNSPECIFIED calendar is never assumed or narrowed by era. Both readings are kept, and the difference is computed for the actual date. | — |
| D4-26 ⚠ | A | "YYYY-YYYY" is proposed as BETWEEN, with FROM_TO offered at confirmation. Never decided silently. | — |
| D4-27 ⚠ | A | The restriction protocol of clarifications §5.5: persisted preview; one-transaction confirmation with revalidation (any difference means STALE, nothing applied); global lock order; deferred integrity triggers; idempotent, retryable confirmation; a single-transaction job path above the interactive limit; an absolute ceiling; never chunked. It is distinct from prohibited automatic propagation. The numeric values are configurable installation settings with the U-3 defaults (ADR-0012 §8). | fixed constants |
| D4-28 ⚠ | **Modified** | **No universal cut-off.** Explicitly recorded year-start conventions are respected in any year. An UNSPECIFIED year start keeps both the 1 January and 25 March readings **in every period**. No convention is inferred from jurisdiction, period, Record, Source or Place. Dual-year semantics are retained (a dual year gives the MARCH_25 reading). Jurisdiction-specific, sourced calendar conventions are a possible **later-phase enhancement**, not Phase 4 functionality (clarifications §2.3). | The proposed `MARCH_25_LAST_YEAR = 1750` (Revision 2) |
| D4-29 | A | Re-proposing a rejected candidate (Mention, identity pair or collective member) creates a new attributed row and requires a rationale. The earlier rejection is shown and never blocks. | — |
| D4-30 ⚠ | **B** | Structured county-formation and boundary-change relationships are **deferred to Phase 6**. Phase 4 keeps dated jurisdiction-containment relationships and sourced historical notes. **Notes are never automatically converted into structured assertions.** | A (`place_derivation_link` in Phase 4) |
| GAS-P4-PLAN-001 ⚠ | **C** (owner, 2026-11-15) | **Record Role withdrawal replaces physical deletion** once Phase 4 is installed. Identity, wording, references and history are preserved. "Remove role" becomes "Withdraw role"; "Restore role" returns the same Role. The migration is additive (`lifecycle` defaults to ACTIVE, with a `BEFORE DELETE` trigger). Withdrawal never reads or changes Mentions or collectives, so nothing hidden can be disclosed. A withdrawn Role's Mentions and collectives stay visible (subject to policy S), are labelled, and are frozen for writes until the Role is restored. Correcting an ACTIVE Role's wording changes no Phase 4 row. Design: clarifications §11; ADR-0012 §5a. | A (block removal); B (allow removal and copy the wording) |

### Open items from the consistency review

**U-1…U-3 were resolved by the owner on 2026-11-15** and are part of the approved record. U-4 and U-5 are notes, not
decisions.

| ID | Item | Status |
|---|---|---|
| U-1 | Place-type seed set, and whether a type is mandatory | **Resolved:** seed **COUNTY and STATE** (category JURISDICTIONAL; L-002). **`place_type` is optional**, so a Place can be saved without a type (A-003) and no administrator setup is needed first. |
| U-2 | Place-name types | **Resolved:** an administrator-extensible vocabulary `place_name_type`, seeded **HISTORICAL, CURRENT and VARIANT** (VARIANT = alternate spelling; BUILD-SPEC §13, L-001). The type is optional on a name. |
| U-3 | D4-27 numeric values | **Resolved:** configurable **installation configuration**, with defaults preview expiry `PT30M`, lock timeout `PT5S`, interactive statement timeout `PT30S`, interactive limit 1,000 items, job timeout `PT10M`, ceiling 50,000. Validated by `check-config` (ADR-0004). **50,000 is also the maximum permitted ceiling:** it may be lowered by configuration, and raising it requires a separately approved architectural revision (review correction PR4-R1). Operational only; no archival meaning; never exported. Keys are in ADR-0012 §8. |
| U-4 | Search usability of approved D4-28 (envelopes about one year wider when the convention is unrecorded) | Note: approved behaviour; the Phase 7 search design must expect it. |
| U-5 | Phase 6 must carry formation and boundary-change relationships (not in BUILD-SPEC §62's Phase 6 list) | Note: a Phase 6 planning obligation. |

The architecture is recorded in [ADR-0012](architecture/ADR-0012-people-dates-places.md), **accepted — architectural
planning, 2026-11-15** ([review record](PHASE-4-PLAN-REVIEW-CORRECTIONS.md)). This is not implementation
authorization.

## Approved decision (owner, 2026-11-17): D4-31 ⚠ Phase 4 WP1 architectural direction

| ID | Chosen | Approved content | Superseded or not chosen |
|---|---|---|---|
| D4-31 ⚠ | **C — Hybrid, with explicit offline maintenance and recovery** (owner, 2026-11-17) | The governing architectural direction for the replacement Phase 4 WP1 design is Architecture C, constrained by Rules C-01…C-12 below. It retains the demonstrated ordinary-operation concurrency, preservation and recovery protections, and replaces the generic maintenance, controller, action and publication framework with a controlled, exclusive offline maintenance and recovery boundary. | **A** — the corrected comprehensive protocol (`PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md` revision 3.9); **B** alone, as a minimal alternative without the retained ordinary corrections |

**Technical basis.** [`PHASE-4-WP1-ARCHITECTURAL-SIMPLIFICATION-ASSESSMENT.md`](PHASE-4-WP1-ARCHITECTURAL-SIMPLIFICATION-ASSESSMENT.md)
(assessed commit `0b8f32b`). The assessment is the basis for this decision. It is **not** an approved implementation
specification, and its proposed mechanisms (for example an operational singleton table, an effect-owner token or a
native fence) are not approved by this entry.

**Rationale.**
- The approved specifications require safe, fail-closed recovery, not unattended continuation or continuous
  availability during maintenance (BUILD-SPEC §56 permits restoring a pre-upgrade checkpoint).
- The comprehensive protocol's ordinary safety corrections are necessary.
- Its generic resumable maintenance controller, protocol epochs, per-connection registrations and generic
  action/window/publication sequences exceeded the approved requirements.
- They also failed to converge across the ninth, tenth and eleventh independent assessments
  ([`ENGINEERING-DESIGN-INSTRUCTIONS.md`](ENGINEERING-DESIGN-INSTRUCTIONS.md) §3, §11).
- Architecture C keeps the demonstrated protections and removes the unnecessary generic coordination.

**Adopted rules (governing architectural requirements for the replacement WP1 design):**

| Rule | Requirement |
|---|---|
| **C-01** Preserve accepted functionality | Preserve all accepted Phase 0–3 functionality, archival identities, security controls, provenance, integrity guarantees and regression protections. |
| **C-02** Retain necessary WP1 corrections | Retain demonstrated corrections for concurrency ordering, physical-content ownership, generation and claim handling, durable evidence and safe operation recovery. The simplification must not reintroduce previously identified deadlocks, unsafe ownership transitions, unauthorized release or overlapping filesystem effects. |
| **C-03** Remove unnecessary generic machinery | Do not carry forward the comprehensive generic maintenance controller, the action/window/publication framework, protocol epochs and per-connection registrations merely because they exist in revision 3.9. Retain an individual mechanism only when an approved requirement or a demonstrated failure case justifies it. |
| **C-04** Exclusive offline maintenance | Use planned, exclusive offline maintenance for incompatible migrations, exceptional restoration and installation rebinding. Allow deliberate administrative recovery after ambiguous failures. Unattended continuation and continuous availability during such maintenance are not required. |
| **C-05** Designated producer host | For version 1, each installation has one designated producer host. Multiple supported web, worker and CLI processes may operate on that host. Remote PostgreSQL and NAS storage remain permissible, subject to verified exclusion, identity, permissions and storage-safety requirements. A local operating-system lock must not be represented as a distributed fence. |
| **C-06** Separate administrative authority | Separate ordinary runtime authority from maintenance and database administrative authority. Apply least privilege. Ordinary runtime credentials must not automatically acquire schema-administration or unrestricted maintenance privileges. |
| **C-07** Verified former-writer exclusion | A replacement worker, administrator or restored installation must not take over a conflicting operation until the former writer is verified unable to continue conflicting database or filesystem effects. A lost PostgreSQL connection, an expired heartbeat, an expired lease or an issued stop request is not sufficient proof. Use verified process termination, proven fencing, verified host or access exclusion, or another demonstrated equivalent. |
| **C-08** Legacy executable exclusion | Prevent incompatible old executables and supported legacy launch paths from restarting or writing during migration and recovery. Maintain exclusion continuously across the offline interval, including interrupted maintenance and unknown database outcomes. |
| **C-09** Fail-closed uncertainty | When ownership, former-writer exclusion, installation identity or required recovery evidence cannot be established, refuse the unsafe conflicting operation. Do not automatically steal ownership after a timeout. Allow unrelated safe operations to continue where the accepted concurrency and authorization rules permit them. |
| **C-10** Bounded historical trust | Adopt the bounded historical-writer trust policy identified as R39-T, with independently verified ownership and conflict checks and refusal of `UNPROVED`, conflicting or otherwise unsafe inherited states. Do not invent missing provenance, retrospectively manufacture target assignments, or treat historical absence as proof of a prior action. Preserve valid repeated repairs and legitimate cross-operation associations. |
| **C-11** Permanent archival identity | Preserve Archive ID, permanent archival identities, original evidence and accepted operation and history records across migration, recovery and restoration. Operational host or installation bindings may change only through authorized, durable, validated procedures. |
| **C-12** Maintain phase boundaries | Keep WP1 focused on the approved concurrency, preservation, maintenance and safe recovery boundaries. Do not prematurely implement the complete Phase 8 backup/restore product or a general-purpose disaster-recovery controller. |

**Approved operational assumptions and administrative recovery model** (as stated by Rules C-04…C-09 and C-11):
- **Producer hosts:** one designated producer host per installation in v1, running any number of supported web,
  worker and CLI processes. Remote PostgreSQL and NAS storage are allowed under verified exclusion, identity,
  permission and storage-safety requirements.
- **Maintenance:** planned, exclusive and offline for incompatible migrations, exceptional restoration and
  installation rebinding. Planned downtime is accepted.
- **Ambiguous failures** (interrupted maintenance, unknown database outcomes, an unverifiable former writer) are
  resolved by deliberate administrative recovery. There is no automatic takeover after a timeout, and legacy
  exclusion stays in force throughout.
- **Least privilege:** ordinary runtime authority is separate from maintenance and database administrative authority.
- **Archival identity:** Archive ID and archival identities are permanent. Host and installation bindings change
  only through authorized, durable, validated procedures.

**Unresolved technical proof obligations** (open engineering obligations, **not** settled design facts; the
specific mechanisms remain subject to the replacement architectural contract and focused feasibility proofs):
1. Verify complete exclusion of incompatible old executable paths.
2. Establish a minimal, provable filesystem effect-owner or fencing mechanism.
3. Verify process-lifetime native locking where selected, including Windows and Linux behaviour.
4. Demonstrate safe handling of blocked NAS or storage I/O and lost PostgreSQL sessions.
5. Define least-privilege runtime and offline administrative role separation.
6. Establish durable, atomic operational binding and transition evidence.
7. Verify historical admission and claim equivalence using realistic inherited-state fixtures.
8. Demonstrate safe intermediate-migration recovery and unknown-COMMIT handling.
9. Preserve PostgreSQL 16/18 and Windows/Linux support.
10. Maintain all previously accepted regression and archival-integrity obligations.

Approval of Architecture C does not prove that any of these is solved.

**What this decision does not do:**
- It selects an architecture. It is **not** WP1 implementation authorization and **not** WP1 acceptance.
- It does not authorize drafting the replacement WP1 architectural contract, the feasibility proofs or any
  implementation. Each requires a separate owner instruction.
- It closes no finding. F5-4, WP1-R1 and GAS-P4-002…GAS-P4-005 remain OPEN. F5-1…F5-3 remain architecturally
  resolved and must survive the replacement design (Rule C-02).
- Revision 3.9 of [`PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md`](PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md) is
  **superseded as the intended architectural direction by the owner's Architecture C decision; retained as
  historical design and review evidence.** It is neither accepted nor implemented, and it is not modified.
- The decisions requested in that proposal (D-LP-1…D-LP-9, Q-36-1 and the rest) are **not** approved by this entry.
  Where a rule above covers the same subject, the rule governs. The examples are C-05 (hosting, compare Q-36-1),
  C-08 (legacy exclusion, compare D-LP-8 (xi)) and C-10 (R39-T, compare D-LP-8 (xii)). A proposal mechanism is
  approved only if the replacement contract carries it forward and the owner approves that contract. D-LP-9 (a)
  remains eligible for separate bounded authorization and is not authorized here.

**Status:**

| Item | Status |
|---|---|
| Architecture C | OWNER APPROVED (2026-11-17) |
| Operating and recovery rules C-01…C-12 | OWNER APPROVED (2026-11-17) |
| WP1 revision 3.9 | Superseded architectural direction; historical evidence retained |
| Replacement WP1 contract | NOT YET AUTHORIZED OR COMPLETED |
| Fencing and exclusion feasibility proofs | PENDING |
| WP1 implementation | NOT AUTHORIZED |
| WP1 acceptance | PENDING |
| WP2 | HOLD |

## Approved decision (owner, 2026-11-18): D4-32 Phase 4 WP1 Architecture C historical admission refusal (OD-7)

| ID | Chosen | Approved content | Not chosen |
|---|---|---|---|
| D4-32 | **Global-first historical admission refusal** (owner, 2026-11-18; Gate 2 correction assignment) | The initial historical admission of the WP1 Architecture C boundary contract MUST refuse READY while unresolved UNPROVED evidence, or a genuine ownership or alias conflict, prevents safe admission. Scoped or class-specific admission is **deferred** until separate owner approval and a proof covering every relevant writer and recovery path. Historical evidence, legitimate repeated repairs, cross-operation associations and the approved R39-T trust premise (D4-31 C-10) are preserved. | Scoped admission now (for example, placing affected operations in BLOCKED and proceeding to READY): deferred, because one blocked operation does not disable every competing writer or recovery path |

**Origin:** contract open decision OD-7 in
[`PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) (§8, §13). The
independent Gate 2 review
([`PHASE-4-WP1-ARCHITECTURE-C-INDEPENDENT-REVIEW.md`](PHASE-4-WP1-ARCHITECTURE-C-INDEPENDENT-REVIEW.md) §10, §13)
recommended global initial refusal.

**What this decision does not do:**
- It decides only the refusal scope.
- It does not accept the boundary contract, which remains DRAFT — NOT ACCEPTED.
- It does not authorize implementation or the feasibility proofs.
- It closes no finding: F5-4, WP1-R1 and GAS-P4-002…GAS-P4-005 remain OPEN.
- It does not resolve OD-1 (D-LP-9 (a)), OD-2 (D-LP-3), OD-3, OD-4, OD-5, OD-6 or OD-8.

WP1 remains unaccepted. WP2 remains on HOLD.

## Approved decision (owner, 2026-11-18): D4-33 WP1 Architecture C Draft 7 Gate A acceptance

| ID | Decision | Approved content |
|---|---|---|
| D4-33 | **ACCEPTED** (owner, effective 2026-11-18) | **Gate A, architectural contract acceptance** ([`ENGINEERING-DESIGN-INSTRUCTIONS.md`](ENGINEERING-DESIGN-INSTRUCTIONS.md) §10A.2) of the WP1 Architecture C boundary contract, **Draft 7**, [`PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) at accepted baseline **`5cfb0b4df6cf244950d6dca52715ffd5c30504b5`** |

**Basis.** The independent verification
[`PHASE-4-WP1-ARCHITECTURE-C-DRAFT7-VERIFICATION.md`](PHASE-4-WP1-ARCHITECTURE-C-DRAFT7-VERIFICATION.md) (Codex;
verified baseline `5cfb0b4`; published in `bb8bdf9632dd5ce32eb0bc91289e585cd6e0081d`) found:
- verdict **ACCEPT CORRECTIONS**;
- D6-N1 architecturally **CLOSED**;
- the remaining architectural (test-specification) qualification of D4-V1 **CLOSED**;
- new findings: **0 BLOCKING, 0 MAJOR, 0 MINOR**;
- no further finite architectural correction identified within its scope.

**Effect.**
- The Architecture C architectural correction cycle is **CLOSED**. No further architectural correction is required by
  the accepted findings.
- The accepted contract's mechanisms are as written at `5cfb0b4`; this entry does not alter them.
- D4-31, D4-32 and the historical correction record (contract drafts, independent reviews and correction responses)
  are preserved unchanged.
- The Draft 7 contract still carries its "DRAFT — NOT ACCEPTED" heading. **This entry is the authoritative record of
  its Gate A acceptance**; the accepted text is not edited.

**Gate boundaries (unchanged by this decision):**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (this entry) |
| **B: feasibility** | **NOT ACCEPTED.** Every feasibility and verification obligation remains open (below). No proof execution is authorized. |
| **C: implementation** | **NOT AUTHORIZED.** No source, SQL, migration, test, deployment or implementation activity. |
| **WP2** | **HOLD** |

**Open obligations carried forward** (not resolved, waived or reclassified by this decision):
- **Feasibility proofs:**
  - P1 process identity;
  - P2 process-lifetime fence;
  - P3 NAS data and namespace completion;
  - Proof 1 (exclusive maintenance boundary);
  - Proof 2 (former-writer fencing, (a)–(q));
  - executing contract §12.1 variants A to C, including building and validating the test-only hooks and the
    client-death harness.
- **Inventories and enforcement:**
  - the full EDT, operation-row-writer and implicit-lock inventory, and the retained-window reorderings (contract
    §5.4.2);
  - outermost-transaction enforcement;
  - renewal performance;
  - B-9 grouping current-run revalidation;
  - integrity and recovery compatibility (§5.8);
  - privilege and deployment work;
  - realistic inherited-state fixtures;
  - the accepted Phase 0–3 and Phase 4 platform and regression matrix (Windows and Linux × PostgreSQL 16 and 18).
- **Open owner decisions:** OD-1 (D-LP-9 (a)), OD-2 (D-LP-3), OD-3 (fence library), OD-4 (mismatch lifecycle),
  OD-5 (receipt representation), OD-6 (administrative principal and grants), OD-8 (host-ID source).
  *Status note (added by D4-34, 2026-11-18): the owner has since selected Option A for OD-3, OD-6 and OD-8 (D4-34).
  Those selections are approved, but their feasibility is **not verified**. OD-1, OD-2, OD-4 and OD-5 remain open.*
- **Open findings:** WP1-R1, F5-4, GAS-P4-002…GAS-P4-005. F5-1…F5-3 remain architecturally resolved and preserved.

**Next step.** A written Gate B feasibility review plan under §10A.1 is required **before** any feasibility proof
execution or Gate B review. That plan, and its execution, need separate owner authorization.

## Approved decision (owner, 2026-11-18): D4-34 WP1 Architecture C Gate B planning selections (OD-3, OD-6, OD-8)

**Status: APPROVED by the owner on 2026-11-18.** The owner selected Option A for each of OD-3, OD-6 and OD-8 of the
accepted Architecture C contract
([`PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md), Draft 7,
accepted at Gate A by D4-33; §6.3, §10.1, §10.2 and §13).

**These selections resolve the preferred approaches, not their outstanding feasibility proofs.** Each selection is
conditional on the verification named below. "Owner selection approved" does not mean "feasibility verified".

| Decision | Selection | Owner selection | Feasibility | Condition | If the condition fails |
|---|---|---|---|---|---|
| **OD-3** Installation-fence implementation | **Option A: Java `FileChannel` first** | **APPROVED** | **NOT VERIFIED** | Successful P2 feasibility proof on the supported Windows and Linux platforms (contract §6.3) | Do **not** adopt JNA automatically. Return to the owner for a separate dependency and alternative-mechanism decision. |
| **OD-6** Administrative principal | **Option A: dedicated non-superuser administrative role**, separate from the runtime role | **APPROVED** | **NOT VERIFIED** | Verification of the exact PostgreSQL privileges and capabilities needed for maintenance, role administration, migrations and backend termination, validated on PostgreSQL 16 and 18 (contract §10.1) | Return the issue to the owner. Do not silently escalate privileges. |
| **OD-8** Host-ID source | **Option A: OS machine identifier** | **APPROVED** | **NOT VERIFIED** | Platform validation on Windows and Linux (contract §10.2) | Return to the owner. Do not silently substitute a provisioned identity file. |

**Requirements preserved with these selections:**
- **OD-3:** the contract's process-lifetime, shared and exclusive lock, protected-object and fail-closed requirements
  (§6.3) are unchanged.
- **OD-6:** runtime code is not granted backend-signalling authority (§10.1). Privileges are not escalated beyond
  what is verified as required.
- **OD-8:** the existing host-binding, clone and isolation, and fail-closed requirements are unchanged. An
  unavailable, unreadable or invalid identifier must not permit an unsafe operation.

**Effect.**
- The contract's §13 table still lists OD-3, OD-6 and OD-8 as open choices, because the accepted contract text is not
  edited. **This entry is the authoritative record of the selections.**
- No accepted mechanism, historical decision, contract draft, independent review or correction response is altered.
- OD-1 (D-LP-9 (a)), OD-2 (D-LP-3), OD-4 (mismatch lifecycle) and OD-5 (receipt representation) are unchanged and
  remain open.
- The open obligations recorded in D4-33 are unchanged. P2, the OD-6 privilege inventory and the OD-8 platform
  validation are among them.

**Gate boundaries (unchanged by this decision):**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | **NOT ACCEPTED.** Proof execution is **NOT AUTHORIZED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

**Next step.** These selections are inputs to the written Gate B feasibility review plan under §10A.1 of
[`ENGINEERING-DESIGN-INSTRUCTIONS.md`](ENGINEERING-DESIGN-INSTRUCTIONS.md). The plan, and its execution, still need
separate owner authorization.

## Approved decision (owner, 2026-11-19): D4-35 WP1 Gate B F-R measurement timebase

**Status: APPROVED by the owner on 2026-11-19.**

**Decision.** The test host's monotonic `System.nanoTime()` clock is the **sole authoritative timebase** for Gate B F-R
(per-operation renewal) performance acceptance in
[`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) §5.9.
- The five-second interval boundaries, readback send times and complete-result receipt times are all measured on that
  one clock.
- It is the accepted Gate B elapsed-time convention. No independent SI-time calibration is required.
- Cross-clock offset, round-trip-time and drift-bound mechanisms do not enter acceptance decisions.
- PostgreSQL `clock_timestamp()`, commit timestamps and time-sync state are corroborative or diagnostic evidence only.

**Basis.** No defensible bound on relative change between the client and PostgreSQL clocks was available within Gate
B's planned harness and scope. Every planned cell runs PostgreSQL on the same host as the harness, so one monotonic
clock removes the cross-clock question.

**Effect.**
- This is a measurement-method decision only. The Architecture C contract and D4-31…D4-34 are unchanged.
- The owner-approved Q-A threshold is unchanged: 100 concurrent RECEIVING uploads per process, at least 60 contiguous
  five-second intervals, zero missed deadlines. Alternate loads and percentiles remain diagnostic only.
- The plan remains DRAFT — NOT APPROVED. Gate B is NOT ACCEPTED, and proof execution is NOT AUTHORIZED. Gate C is NOT
  AUTHORIZED. WP2 is HOLD.

## Approved decision (owner, 2026-11-19): D4-36 WP1 Gate B feasibility plan acceptance

**Status: ACCEPTED by the owner on 2026-11-19.**

**Decision.** [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) **Revision 6**, at baseline
`709da2cc181caf8d3245a29c8bed557a866ebf60`, is the **governing Gate B planning baseline** for WP1 Architecture C
(ENGINEERING-DESIGN-INSTRUCTIONS.md §10A.1).

**Independent review (preserved).**

| Item | Record |
|---|---|
| Reviewer | Codex (independent), consolidated Gate B plan review under §10A.4, with targeted verifications |
| Reviewed SHA | `709da2cc181caf8d3245a29c8bed557a866ebf60` |
| Disposition | **ACCEPT CORRECTIONS** |
| GB-P1 (MAJOR): F-R acceptance rule and evidence | **CLOSED** (Revisions 3–6; D4-35 timebase) |
| GB-N1 (MINOR): P2 second-channel negative control | **CLOSED** (Revision 3) |
| GB-N2 (MINOR): observer authority and placement | **CLOSED** (Revision 3) |

The review reports were delivered to the owner and are not published in the repository at this baseline. Their
finding text is the reviewer's; this entry records only the dispositions.

**Effect.**
- The plan's header still reads "DRAFT — NOT APPROVED". The accepted text is not edited; **this entry is the
  authoritative record of its acceptance**, as D4-33 is for the contract.
- The plan's requirements, the Architecture C contract and D4-31…D4-35 are unchanged. No new requirement is added.
- Accepting the plan does not execute or accept any proof. Execution still needs the plan's §10 authorizations that
  are not yet recorded (AU-3 to AU-7, AU-9, AU-10). AU-1, AU-2 and AU-8 are satisfied by the review, the 2026-11-19
  scope clarification and this decision.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan **ACCEPTED** (this entry). Proofs **NOT EXECUTED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-11-26): D4-37 WP1 Gate B execution preparation authorization

**Status: APPROVED by the owner on 2026-11-26.**

**Decision.** The owner authorizes Gate B **execution preparation** under
[`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) Revision 6 (D4-36), by recording authorizations AU-3,
AU-4, AU-5, AU-6, AU-7 and AU-10 of plan §10, and execution decisions OD-R5 and OD-R10. It is based on the
Gate B execution readiness assessment of 2026-11-26 (delivered to the owner; not published in the repository).
**AU-9 (proof execution) is not granted.**

**Baseline.** `phase-4` at `5eda5bc4015a50ba2b374b004a42dfbde5f02b7a`; Architecture C contract accepted (D4-33);
F-R timebase D4-35; plan Revision 6 accepted at `709da2cc181caf8d3245a29c8bed557a866ebf60` (D4-36).

| ID | Authorization |
|---|---|
| **AU-3** | Branch `phase-4-gate-b-feasibility`, created from exactly `5eda5bc4015a50ba2b374b004a42dfbde5f02b7a`, for test-only prototype code (plan §4.2). Scope: effect-owner token columns and T-1…T-7 transactions; `installation_state` and the OD-5 receipt stand-in; the `FileChannel` installation fence with file-identity check; the maintenance-tool prototype; the process-identity classifier; the machine-identifier reader; the outermost-transaction guard; per-operation receiver renewal; the harness (launcher and process oracle, independent observer, barrier functions, acquisition instrumentation, client-death and F-R harnesses, evidence writer); role grant scripts; a branch-only workflow. Prototype edits to production classes are allowed **on that branch only**, at minimum `IngestionService`, `FileOperationRepository`, `RecoveryService`, `QuarantineMoves`, `QuarantineRepository`, `UnresolvedObjectRepository` and `OperationAdminService`. Requirements: every prototype class, migration, SQL object and test hook is identified as test-only; test migrations use a non-colliding range or location; no new runtime dependency; no new test-only Java library without separate approval; **Sysinternals Handle** authorized on Windows test hosts with version and SHA-256 pinned; nothing from the branch is merged into `phase-4`, `main` or an accepted tag; the branch workflow **fails closed**: a push alone does not start feasibility proofs before AU-9. |
| **AU-4** | GitHub-hosted cells **L16** (Ubuntu 24.04, PostgreSQL 16), **L18** (Ubuntu 24.04, PostgreSQL 18), **W16** (Windows Server 2025, PostgreSQL 16), **W18** (Windows Server 2025, PostgreSQL 18). Preparation of scratch databases, test service accounts, systemd and WinSW services and the disposable environments is authorized. The destructive actions of the readiness assessment §3.5 are approved **in scope** for designated disposable environments only; their **execution remains subject to AU-9**. No production database, genealogy data, owner credential or production storage. Public visibility of sanitized prototype code and evidence is accepted. **V-H persistence (OD-R3 Option A):** two owner-hosted Hyper-V Generation 2 VMs, `GAS-GateB-Linux` (Ubuntu Server 24.04 LTS) and `GAS-GateB-Windows` (Windows Server 2025 Evaluation, subject to applicable licensing), run sequentially, with checkpoints, no host shared folders and no access to owner archive storage; no PostgreSQL; no destructive test on the physical workstation; existing Hyper-V configuration, unrelated VMs and drive mirroring preserved. Local working files only under `F:\GAS-GateB\` (`ISO`, `Linux`, `Windows`, `Evidence`, `Scripts`); working budget at most 140 GB; at least 30 GB kept free on F:; stop and report if either limit would be exceeded. Official installation media with available integrity verification. **Final cleanup**, after results review, owner acceptance and confirmation that no further runs are needed: verify permanent evidence preservation, obtain owner confirmation, then remove the two VMs, their disks, checkpoints, clones, media and temporary files, and report recovered space. |
| **AU-5** | A dedicated test-only receipt table satisfying contract §9.2, labelled **"OD-5 dedicated-table stand-in"**; representation-dependent results identified. The OD-4 exclusion exactly as plan §4.3. OD-1, OD-2, OD-4 and OD-5 remain open. |
| **AU-6** | Proof 1 legacy artifacts: Phase 3 accepted `c494d6ac36e0930d56944d43762b1ffe138a1b6c`; Phase 4 legacy `9eb66ea8dc3595e131efa138258d8bd4288dae0d`. Built with JDK 21 and the pinned Maven wrapper; commit identity and JAR SHA-256 recorded; the same binaries used across applicable cells. Use of the Phase 4 artifact does not accept its implementation. |
| **AU-7** | NFS feasibility testing is **deferred**. Reported NOT RUN: P3; Proof 2 (b) NFS variant; Proof 2 (g) NFS variant; NAS-labelled Proof 1 cases. The conservative route remains for unverified storage configurations. Proof 2 (q) remains in scope. NFS and other NAS protocol support are not withdrawn. |
| **AU-10** | Results `docs/PHASE-4-WP1-GATE-B-RESULTS.md` and raw evidence `test-evidence/gate-b/`, both on the feasibility branch; per-run SHA-256 manifests; evidence committed after sanitization; naming or branch-only ignore rules that prevent accidental log exclusion; compression of large diagnostic evidence where appropriate. Workflow artifacts are temporary transport only. No credentials, secrets, personal genealogy data or sensitive host information. The feasibility branch is retained: no force-push or deletion. Evidence tagging is deferred until after independent results review. |
| **OD-R5** | If no valid Windows real-kernel stall method is identified, Proof 2 (b) on Windows runs as a **labelled Java-seam test**; the real-kernel claim is reported INCONCLUSIVE or NOT RUN as appropriate and is never credited by the Java-seam test. |
| **OD-R10** | The test-only F-R prototype may use **fixed-rate scheduling**. Every accepted F-R criterion is preserved: 100 concurrent RECEIVING uploads per process; five-second renewal intervals; at least 60 contiguous intervals; zero missed deadlines; the D4-35 timebase; all Revision 6 transaction-attribution, readback and outcome rules. The renewal period is not shortened and no criterion is relaxed. |

**Restrictions.** AU-9 proof execution NOT AUTHORIZED; no feasibility proof and no destructive proof action is
executed; the accepted architecture and plan are unchanged; Gate C is not begun; no feasibility code is merged into a
production branch; no accepted implementation is tagged; no incremental expenditure is authorized. Routine preparation
decisions within this authorization need no further owner approval.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan ACCEPTED (D4-36). Execution preparation AUTHORIZED (this entry). Proof execution (AU-9) **NOT AUTHORIZED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-12-01): D4-38 WP1 Gate B preparation continuation and shakedown authorization

**Status: APPROVED by the owner on 2026-12-01.** Recorded on branch `phase-4-gate-b-feasibility` only. The
corresponding administrative update of `phase-4` is **deferred** (the owner's instruction: `phase-4` and `main` are
not modified by this assignment).

**Basis.** The Gate B preparation report of 2026-11-27
([`PHASE-4-WP1-GATE-B-PREPARATION-REPORT.md`](PHASE-4-WP1-GATE-B-PREPARATION-REPORT.md)) and the owner's
continuation assignment of 2026-12-01. D4-37 remains in force; this decision adds to it and changes no accepted
requirement.

| Part | Decision |
|---|---|
| **A: GAS-GB-PREP-008** | **Option B APPROVED.** Separately authorized, **non-evidentiary shakedown** testing before AU-9, solely to exercise and debug prototype mechanics, runners, infrastructure and evidence collection. Disposable GitHub-hosted cells only (Ubuntu 24.04, Windows Server 2025, PostgreSQL 16 and 18), scratch databases and manufactured data; never the owner's workstation or persistent local VMs. A distinct, explicit, fail-closed shakedown authorization that does **not** satisfy the AU-9 guard; ordinary publication must not start a shakedown; formal proof entry points keep requiring AU-9. Every run and output labelled **HARNESS SHAKEDOWN — NOT GATE B EVIDENCE**, kept apart from `test-evidence/gate-b/` (in `test-evidence/gate-b-shakedown/`), unsuccessful runs retained; no shakedown result is credited toward Gate B. Previously approved destructive actions only within the disposable GitHub environment and the D4-37 and plan safety boundaries; no new destructive operation or environment. No paid GitHub Actions capacity. |
| **B: GAS-P4-006** | **APPROVED.** Correct `RecoveryIT.requirement1_aSlowButActiveUploadIsNeverDiscardedByRecovery` and `Phase2AuditCorrectionsIT.gasP2_001_aLiveReceiverBlockedLongerThanTheTimeoutKeepsItsUpload` (accepted Phase 2 test code), preserving GAS-P2-001; separate commit; subject to independent verification before incorporation into an accepted application baseline. Transfer into the governing application branch remains separately controlled. |
| **C: Publication** | **APPROVED.** Publish the five recovered commits (`ac3a971`…`13e0c74`) to `origin/phase-4-gate-b-feasibility`, and subsequent commits of this assignment to that branch for authorized CI and shakedown activity. Fast-forward only. No merge, integration pull request, acceptance tag or change to `phase-4` or `main`. |

**Still NOT AUTHORIZED:** AU-9 proof execution; `gateb/AU-9.authorization`; setting `GAS_GATEB_AU9`; formal Gate B
dispositions from shakedowns; Gate B acceptance; Gate C; WP2; changes to `main` or `phase-4`; merging the feasibility
branch; force-push or history rewrite; acceptance tags; genealogy or archival data; destructive testing on the owner's
workstation; local Hyper-V VM installation or manipulation; new external dependencies; NFS execution (AU-7 deferral);
any incremental expenditure.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan ACCEPTED (D4-36). Execution preparation AUTHORIZED (D4-37), continued with non-evidentiary shakedown (this entry). Proof execution (AU-9) **NOT AUTHORIZED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-12-04): D4-39 WP1 Gate B consolidated corrective-work authorization

**Status: APPROVED by the owner on 2026-12-04.** Identifier D4-39 confirmed available (D4-38 was the last recorded
entry). Recorded on branch `phase-4-gate-b-feasibility` only. **Administrative reconciliation required:** D4-38 and
D4-39 are to be copied into the `phase-4` register when the owner next authorizes a change to that branch; `phase-4`
and `main` are not modified by this assignment.

**Basis.** The consolidated independent (Codex) Gate B preparation review of 2026-12-03, preserved unaltered as
[`PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-PREPARATION-REVIEW.md)
(SHA-256 `06c0215380a6bdd1de480ea699d3a61726fd84578b53c32d021112dd9f73b05e`, identical to the owner-supplied
`Gate-B-Independent-Preparation-Review.md`), reviewing `cf000438416f65b6a90ff85ac89979366820d36f`; and the owner's
"Gate B Consolidated Corrective-Work Assignment" of 2026-12-04. Starting commit verified:
`cf000438416f65b6a90ff85ac89979366820d36f` (local = remote; clean; `phase-4` `776af970…`, `main` `20d68c13…`).

| Part | Decision |
|---|---|
| **A: Review acceptance** | The owner accepts the independent review and its **REVISIONS REQUIRED** verdict. Its finding dispositions and severities are the corrective-work baseline: PREP-001 PARTIALLY CLOSED; PREP-002, -003, -004, -005, -008 CLOSED; PREP-006 PARTIALLY CLOSED; PREP-007 OPEN; PREP-009 OPEN; PREP-010 OPEN; PREP-011 PARTIALLY CLOSED; GB-IR-01…04 BLOCKING; GB-IR-05…08 and GB-IR-10 MAJOR; GB-IR-09 MINOR; GAS-P4-006 CLOSED (test-only correction); GAS-P4-007 OPEN, MAJOR; GAS-P4-008 OPEN, MAJOR. Not acceptance of Gate B preparation or Gate B. |
| **B: Process identity** | Preserve separate Windows service accounts. Investigate stable OS-derived process identities and narrowly scoped observation rights. No blanket privilege, shared service account, new runtime dependency or permanent identity-contract change without further owner approval. |
| **C: Migration atomicity** | Investigate supported Flyway configuration and transaction boundaries before any change to E-5 or the accepted recovery architecture; candidates may be evaluated in the isolated feasibility environment. Permanent migration-policy changes that alter accepted deployment requirements need further owner approval. |
| **D: Linux service layout** | Evaluate the systemd vendor-directory layout and native masking against accepted installation, upgrade, exclusion and restoration requirements. Permanent layout approval deferred until supported by evidence. |
| **E: PostgreSQL backend identity** | Investigate and implement a narrowly scoped correction within existing runtime privilege boundaries; no broader statistics, signalling or administrative authority. |
| **F: Windows filesystem stall scope** | Retain the real-kernel obligations; correct the unsupported attribution of Windows Proof 2 (g) to OD-R5; the Java-seam authorization is not extended. |
| **G: Legacy executable provenance** | Preserve both workstation and hosted binary identities; investigate the difference; the formal executable identity policy is deferred. |
| **H: Regression and remaining corrections** | GAS-P4-006 accepted for eventual separately controlled transfer. Isolated correction and investigation of GAS-P4-007, GAS-P4-008 and the remaining routine harness, evidence, coverage and preparation findings authorized. |
| **I: Consolidated corrective assignment** | This assignment is authorized, including bounded disposable hosted shakedowns within the D4-38 limits. AU-9, persistent VM preparation, Gate C and WP2 holds retained. Investigative authority is not permanent architectural approval. |

**Still NOT AUTHORIZED:** AU-9 proof execution; `gateb/AU-9.authorization`; `GAS_GATEB_AU9`; formal Gate B
dispositions from shakedowns; Gate B acceptance; Gate C; WP2; persistent VM provisioning or execution; AU-7 NFS/NAS
execution; changes to `main` or `phase-4`; merging the feasibility branch; pull requests; force-push or history
rewrite; acceptance tags; genealogy or archival data; destructive testing on the owner's workstation; new
dependencies; permanent changes to the token representation, identity model, privilege boundary, namespace policy,
service accounts, migration policy or Linux layout; any incremental expenditure.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan ACCEPTED (D4-36). Preparation: **REVISIONS REQUIRED** (independent review, accepted by D4-39). Corrective work AUTHORIZED (this entry). AU-9 **NOT AUTHORIZED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-12-07): D4-40 WP1 Gate B consolidated final preparation authorization

**Status: APPROVED by the owner on 2026-12-07.** Identifier D4-40 confirmed available before recording (D4-39 was the
last recorded entry; no other occurrence of "D4-40" existed in the repository at `edd08a8`). Recorded on branch
`phase-4-gate-b-feasibility` only. **Administrative reconciliation required:** D4-38, D4-39 and D4-40 are to be copied
into the `phase-4` register when the owner next authorizes a change to that branch; the proposed text is in
[`PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md`](PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md).
`phase-4` and `main` are not modified by this assignment.

**Basis.** The independent (Codex) Gate B consolidated corrective-work review of 2026-12-07, preserved unaltered as
[`PHASE-4-WP1-GATE-B-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md)
(SHA-256 `c3ad4c72ec972362b133aa11854bb80afff2d9969184ae7196f74bfcb057b11f`, identical to the owner-supplied
`Gate-B-Independent-Corrective-Work-Review.md`), reviewing `edd08a896c94e65e918f9d4993aa396154b527e4` against
`cf000438416f65b6a90ff85ac89979366820d36f`; and the owner's "D4-40 Consolidated Final Preparation Assignment" of
2026-12-07. Starting state verified: branch `phase-4-gate-b-feasibility` at `edd08a8…` (local = published; clean);
`phase-4` `776af970…`; `main` (published) `20d68c13…`; local `main` 36 commits ahead of its tracking branch (unrelated
owner history, untouched); contract `5cfb0b4…` and plan Revision 6 `709da2c…` present.

| Part | Decision |
|---|---|
| **D4-40A: Review acceptance** | The independent corrective-work review and its **REVISIONS REQUIRED** verdict are accepted; its findings and remaining obligations govern the final preparation assignment. Not acceptance of the reviewed implementation. |
| **D4-40B: Architecture C** | Retained, with the eight conditional candidate approvals D-1, D-2, D-3, D-5, D-6, D-7, D-8, D-9 (below). No fundamental redesign. A specific premise is investigated only on new material evidence of a defect. |
| **D4-40C: Final preparation** | FP-01…FP-12 authorized on the feasibility branch, including the additional safety, correctness and verification requirements identified by the review. |
| **D4-40D: Hosted shakedowns** | Bounded, non-evidentiary hosted verification under D4-38; all D4-37/D4-38 restrictions, prerequisite enforcement, evidence classifications and stop conditions preserved. |
| **D4-40E: GAS-P4-007 residual** | The unresolved historical failure cause is accepted as nonblocking for continued preparation; the original finding and evidence are preserved; no undirected repetitions; further investigation only on recurrence or new discriminating evidence. |
| **D4-40F: Archive preservation** | The independent verification of all 85 archived ZIP files is accepted; originals preserved unchanged; no repair, repacking, replacement or redownload. |
| **D4-40G: Administrative reconciliation** | Exact decision records and proposed governing-document amendments are prepared; `phase-4` is not modified. |
| **D4-40H: Persistent VM preparation** | Expanded persistent VM procedures and schedules (reboot, maintenance exclusion) are prepared; no persistent VM is provisioned or executed. |
| **D4-40I: Holds** | Independent review of the completed preparation is required before further authorization. AU-9 NOT AUTHORIZED; Gate B unaccepted; Gate C NOT AUTHORIZED; WP2 HOLD. |

**Conditional candidate approvals (owner, recorded with D4-40; proposals in
[`PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md`](PHASE-4-WP1-GATE-B-OWNER-DECISION-PROPOSALS.md)).** Adoption is
within the feasibility branch only; none is a permanent product acceptance or a governing-text amendment.

| ID | Approval and conditions |
|---|---|
| **D-1** | OS-native process identity (Alternative A): Linux boot identity and kernel process-start ticks; versioned identity representation; trusted process observation; conservative Windows refusal; separate service accounts preserved. Persistent reboot verification required. |
| **D-2** | Flyway `flyway.postgresql.transactional.lock=false` (Alternative A): supported single-connection path and session advisory lock; managed transactional migrations, migration/history and SEED atomicity, recovery classifications, concurrent serialization and the single Archive ID preserved; connection loss and installation-fence behaviour verified independently. |
| **D-3** | Linux units in `/usr/local/lib/systemd/system` (Alternative A); native systemd masking retained; safe upgrade, administrator configuration protection, restartable recovery, exact restoration; persistent reboot verification required. |
| **D-4** | PostgreSQL backend identity: a correction within the existing contract; no owner decision; remaining safety and verification work completed. |
| **D-5** | Bounded disposable-hosted-runner oplock experiment for a genuinely stalled rename with an attributable kernel-wait witness. No OD-R5 extension, no waiver of the real stalled-copy obligation, no driver, privilege expansion or new dependency. |
| **D-6** | Legacy build JVM time zone pinned to UTC (Alternative 3); both historical digest sets and the source pins preserved; approved UTC digests (`3ec9680e…`, `9b9ec112…`) required before proof launch; same-run identity verification preserved. |
| **D-7** | Official `actions/cache` pinned to an exact commit SHA; caching initially restricted to the approved pristine Maven distribution archive; restored archive integrity verified before extraction and execution. No mirror, version, checksum or unrelated dependency change. |
| **D-8** | Expanded persistent verification prepared: process identity across reboot; Linux maintenance exclusion and restoration across reboot. Provisioning and execution deferred. |
| **D-9** | Reconciliation of D4-38, D4-39 and subsequent approvals prepared; modification of `phase-4` separately held. |

**Still NOT AUTHORIZED:** AU-9 proof execution; `gateb/AU-9.authorization`; `GAS_GATEB_AU9`; formal Gate B
dispositions from shakedowns; Gate B acceptance; Gate C; WP2; persistent VM provisioning, execution or media
acquisition; AU-7 NFS/NAS execution; changes to `main` or `phase-4`; merging the feasibility branch; pull requests;
force-push or history rewrite; branch deletion; acceptance tags; genealogy or archival data; destructive testing on
the owner's workstation; host networking, service or PostgreSQL changes; new dependencies, drivers, brokers, services
or privileges; Java, Maven, Flyway or PostgreSQL version changes; a Maven mirror; silent replacement of approved
executable digests; transfer of feasibility corrections to governing branches; any incremental expenditure.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan ACCEPTED (D4-36). Corrective work: **REVISIONS REQUIRED** (independent review, accepted by D4-40A). Final preparation AUTHORIZED (this entry). AU-9 **NOT AUTHORIZED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-12-09): D4-41 WP1 Gate B consolidated corrective implementation and verification

**Status: APPROVED by the owner on 2026-12-09** (all ten proposed D4-41 recommendations, without modification).
Identifier D4-41 confirmed available before recording (D4-40 was the last recorded entry; no occurrence of "D4-41"
existed in the repository at `cf0c4fb`). Recorded on branch `phase-4-gate-b-feasibility`. The administrative
transcription of D4-38…D4-40 into `phase-4` authorized by D4-41G is a separate, administrative-only change.

**Basis.** The independent (Codex) Gate B final preparation review of 2026-12-08, preserved unaltered as
[`PHASE-4-WP1-GATE-B-INDEPENDENT-FINAL-PREPARATION-REVIEW.md`](PHASE-4-WP1-GATE-B-INDEPENDENT-FINAL-PREPARATION-REVIEW.md)
(SHA-256 `3b46ee7fe79d938e44f0b5b6c6b302e8d24e07a97cddd045b739d308bf29128b`, identical to the owner-supplied
`Gate-B-Independent-Final-Preparation-Review.md`), reviewing `edd08a896c94e65e918f9d4993aa396154b527e4` →
`cf0c4fbe7247e6830a08c40793a8f2ba71592ac8` (implementation `b1ba249e…`, tested `8eff11f6…`); verdict **REVISIONS
REQUIRED**, Architecture C viable with conditions (15 CLOSED, 11 PARTIALLY CLOSED, 3 OPEN existing findings; new
FP-IR-01 OPEN). And the owner's "D4-41 Consolidated Corrective Implementation and Verification Assignment" of
2026-12-09 (CP-01…CP-08). Starting state verified: feasibility `cf0c4fb…` (local = published; clean); `phase-4`
`776af970c506a22314938f1a5397341709d1574f`; published `main` `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4` (local `main`
36 commits ahead: unrelated owner history, untouched); contract `5cfb0b4…` and plan Revision 6 `709da2c…` present.

| Part | Decision |
|---|---|
| **D4-41A: Independent review disposition** | The REVISIONS REQUIRED verdict, the independent finding dispositions and the continued viability of Architecture C are accepted. |
| **D4-41B: Consolidated corrective implementation** | One bounded CP-01…CP-08 corrective assignment on the feasibility branch, including targeted non-proof verification under existing restrictions (D4-38 hosted shakedowns; NOT GATE B EVIDENCE). |
| **D4-41C: Windows stalled-rename witness** | The bounded native rename preparation witness (D-5) is accepted. All formal product-path requirements and OD-R5 are retained unchanged. |
| **D4-41D: Windows stalled-copy verification direction** | The dedicated-VHDX and ETW calibration direction is adopted conditionally. Execution authorization is deferred until the reviewed persistent environment is ready. |
| **D4-41E: Legacy-token reconciliation** | Preparation of a narrowly scoped, auditable offline reconciliation procedure is authorized. No execution, token erasure or automatic reclamation. |
| **D4-41F: Governing amendments** | The independent amendment dispositions and replacement language are adopted; a revised package is prepared without substantive governing-branch changes. |
| **D4-41G: Administrative reconciliation** | A separate administrative-only `phase-4` change recording D4-38…D4-40 and the corresponding status text is authorized, preserving exact provenance and all holds. No implementation transfer. |
| **D4-41H: Persistent VM preparation and authority** | Procedure and guard corrections, including hard resource limits, are authorized. Media acquisition, provisioning, operative authorization records and execution are deferred. |
| **D4-41I: Maven dependency reliability** | Bounded classified infrastructure retries within included capacity are retained. No dependency cache; no automatic retry of test failures. |
| **D4-41J: Correction transfers and independent review** | Implementation transfers are deferred. Independent verification of the corrective package is required before further execution authorization. All existing gates and holds retained. |

**Still NOT AUTHORIZED:** AU-9 proof execution and any operative AU-9 or persistent-verification record; formal Gate B
schedules; Gate B acceptance; Gate C; WP2; persistent VM provisioning, execution or media acquisition; Windows
stalled-copy calibration; AU-7 network-filesystem verification; drivers, filters, new dependencies, privileges,
brokers, ledgers or infrastructure; a Maven dependency cache; automatic retry of behavioural failures; transfer of
feasibility implementation to governing branches (GAS-P4-006/008/009 included); pull requests, merges, tags,
force-push, history rewrite, branch or evidence deletion; actual archival data; destructive workstation experiments;
host networking, security or service changes; any additional expenditure.

**Gate boundaries:**

| Gate | Status |
|---|---|
| **A: architectural contract** | **ACCEPTED, 2026-11-18** (D4-33) |
| **B: feasibility** | Plan ACCEPTED (D4-36). Final preparation: **REVISIONS REQUIRED** (independent review, accepted by D4-41A). Corrective package AUTHORIZED (this entry). AU-9 **NOT AUTHORIZED**. Gate B **NOT ACCEPTED**. |
| **C: implementation** | **NOT AUTHORIZED** |
| **WP2** | **HOLD** |

---

## Approved decision (owner, 2026-12-09): D4-42 WP1 Gate B consolidated corrective implementation (FC-01…FC-08)

**Status: APPROVED by the owner on 2026-12-09** (all ten D4-42 recommendations). Identifier D4-42 confirmed available
before recording (no occurrence of "D4-42" in the repository at `bbca739`). Recorded on branch
`phase-4-gate-b-feasibility` only; no governing-branch change is authorized by D4-42.

**Basis.** The independent (Codex) D4-41 corrective work review of 2026-12-09, preserved unaltered as
[`PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-41-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md)
(SHA-256 `68da2431e6c08f3334d10f2a76dd0648ca466c2ee1be073f279b525749da6feb`, identical to the owner-supplied
`Gate-B-D4-41-Independent-Corrective-Work-Review.md`), reviewing `cf0c4fb…` → `bbca739…` (tested `de131ad…`); verdict
**REVISIONS REQUIRED — RETAIN ARCHITECTURE C** (21 CLOSED, 14 PARTIALLY CLOSED, 2 OPEN: GAS-P4-017, GAS-P4-018). And the
owner's "D4-42 Consolidated Corrective Implementation Assignment" of 2026-12-09. Starting state verified: feasibility
`bbca739470e282abfa8733971a5c58b78787100d` (local = published; clean); `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`;
published `main` and `phase-3` `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`; `phase-2` `76adf06d53ca4d1af8faa76b61bdbd535c971cac`;
contract `5cfb0b4…` and plan Revision 6 `709da2c…` present.

| Part | Decision |
|---|---|
| **D4-42A** | Independent D4-41 review and REVISIONS REQUIRED verdict accepted; Architecture C retained; independently established closures, archive integrity and the administrative reconciliation accepted within their reviewed scopes. |
| **D4-42B** | Preparation of a representative installer-shaped Windows installation and staging location under a verified trusted ancestor chain (prefer protected installation-local ProgramData); D: placement and broad shared ACLs retained as negative controls; no trusted-SID or privilege expansion for test infrastructure. |
| **D4-42C** | FC-01…FC-08 authorized; accepted functionality and assertions preserved; no broad architectural investigation, new dependency, expanded privilege or paid expenditure. |
| **D4-42D** | Checkpoint-free sequential Windows VM planning within existing limits; separate clone accounting, exact evidence preservation, explicit cleanup authority; infeasible clone configurations deferred. No provisioning or execution. |
| **D4-42E** | Bounded non-evidentiary hosted shakedowns (D4-38) after implementation; complete ordinary CI including both Windows native-service cells; only affected schedules repeated; adverse observations preserved. |
| **D4-42F** | Independent Revision 2 dispositions accepted; Revision 3 prepared; no substantive governing adoption; B-7 persistent deferral preserved. |
| **D4-42G** | Offline legacy-token procedure retained as a proposal, requiring independent backend identity and target-I/O quiescence evidence even after an ended boot; no automatic or operative clearing. |
| **D4-42H** | Persistent provisioning, V-H and D-8 execution, stalled-copy calibration and representative copy execution remain deferred; the VHDX/ETW calibration direction remains conditionally accepted; no obligation waived. |
| **D4-42I** | Classified bounded infrastructure retries retained; no Maven dependency cache; included capacity only; no paid expenditure. |
| **D4-42J** | Transfers deferred; independent Codex review required before persistent preparation acceptance or further execution authority; closed mechanisms not reopened without material justification; all holds maintained. |

**Holds:** AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD; persistent provisioning and
execution, calibration, operative reconciliation, transfers and governing amendments NOT AUTHORIZED.

### D4-42 continuation approval (owner, 2026-12-10) — supplements D4-42A–J; not a new decision identifier

**Provenance.** The owner's "D4-42 Corrective Implementation — Authorized Continuation" assignment of 2026-12-10,
§1, records that the owner explicitly approved both continuation decisions on 2026-12-10. It instructs that the
approval be recorded on the feasibility branch and that **no D4-43 be created**. Recorded by the builder (Claude Code)
on `phase-4-gate-b-feasibility` from verified continuation head `900734b0a355e66ac50e2d2876b520c0388e536f` (local =
published; clean). The interim builder report was preserved before replacement as
`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-42-Interim-Corrective-Work-Report.md`
(SHA-256 `2cd7089e82e1b3862ea545dd71f536fc772efff218cb527af8a0879af5c1216c`, 16,436 bytes, byte-identical to the
interim `Gate-B-D4-42-Consolidated-Corrective-Work-Report.md`).

| Continuation decision | Approved text (summarised from the owner assignment §1) |
|---|---|
| **1** | Continue the outstanding FC-01…FC-08 work under the original D4-42 authorization. Preserve the delivered implementation, the successful ordinary CI baseline (run 48473934952 at `0a90c5e`), accepted functionality and independently established closures. |
| **2** | Bounded restructuring of the Windows hosted harness is authorized to resolve GAS-P4-021 within FC-04 and FC-08. It requires the exact ADR-0010 service identities, representative protected installation placement and preservation of all required concurrent-subject assertions. It does not broaden the trusted-SID model, introduce new privileges or weaken verification requirements. |

These decisions supplement D4-42A–J. They do not replace, supersede or broaden the remaining authorization
boundaries. The D4-42 holds above are unchanged, and no operative persistent or AU-9 record is created.

## Approved decision (owner, 2026-12-10): D4-43 WP1 Gate B consolidated bounded corrective work (CP-01…CP-06)

**Status: APPROVED by the owner** (all eight D4-43 decisions, owner assignment "D4-43 Consolidated Bounded Corrective
Work Assignment", §1 and §5). These are owner-approved decisions, not builder recommendations. Identifier D4-43
confirmed available before recording: its only prior occurrence in the repository is the D4-42 continuation clause
"no D4-43 be created". Recorded by the builder (Claude Code) on branch `phase-4-gate-b-feasibility` only. No
governing-branch change is authorized by D4-43.

**Starting state verified.**
- Feasibility branch `a9b068d71c00a6ef7719ee90e33aabf06890db04`: local = published, clean.
- D4-42 final executable baseline `50041fd31409011c42a8102f7583bbe2be7657c5`; final behavioral correction `c44950c`.
- `bbca739…`, `0a90c5e…`, `900734b…`, `e2c8676…` and `b51babc…` are ancestors of the starting head.
- `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`.
- `main` and `phase-3` `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`; `phase-2` `76adf06d53ca4d1af8faa76b61bdbd535c971cac`.
- Contract `5cfb0b4…` and plan Revision 6 `709da2c…` are present.

**Basis.** The independent (Codex) D4-42 consolidated corrective work review of 2026-12-10, preserved unaltered as
[`PHASE-4-WP1-GATE-B-D4-42-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-42-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md).
- SHA-256 `30880f88baf9f0683c6a472c7e896e63db9ed43649947a65b85d1534f0f1e072`, 39,291 bytes, identical to the
  owner-supplied `Gate-B-D4-42-Independent-Corrective-Work-Review.md`. Git text conversion is unset.
- It reviews `bbca739…` → `a9b068d…`, with final executable `50041fd…`.
- Verdict: **REVISIONS REQUIRED — RETAIN ARCHITECTURE C**. Findings: 45 total, 28 CLOSED, 16 PARTIALLY CLOSED, 1 OPEN
  (D4-42-IR-01). No previous closure reopened.

Retained report identities:
- D4-41 review `68da2431e6c08f3334d10f2a76dd0648ca466c2ee1be073f279b525749da6feb`.
- D4-42 interim report `2cd7089e82e1b3862ea545dd71f536fc772efff218cb527af8a0879af5c1216c` (16,436 bytes).

| Part | Decision (owner-approved text, summarised from the assignment §5) |
|---|---|
| **D4-43A** | Accept the D4-42 independent REVISIONS REQUIRED verdict; retain Architecture C; preserve all independently established finding closures; accept the independently reconciled 152-ZIP evidence archive, including the explained SD-36 incomplete infrastructure artifact. |
| **D4-43B** | Authorize the bounded GAS-P4-026 product installer correction: establish the required trusted owner and protected security descriptor for newly created installation-controlled objects; do not silently change ownership of existing customer directories or shared ancestors; no expanded trusted-SID policy. |
| **D4-43C** | Authorize replacement of the guarded Windows external unzip dependency using an existing supported platform facility, preserving authenticated Maven distribution identity, safe extraction, private execution inputs, cache restrictions and discriminating negative controls; no new project dependency or Maven dependency cache. |
| **D4-43D** | Authorize ordinary regression testing, final guarded preparation and narrowly targeted W16 observer-lifecycle and dependent verification; preserve all shakedown restrictions, prerequisite rules and classified infrastructure retry limits; do not repeat unaffected investigations solely for commit uniformity. |
| **D4-43E** | Authorize correction of exact record-to-medium binding, independent authority provenance, actual execution binding and associated export and cleanup preparation; synthetic and nonoperative verification only; no persistent provisioning, execution, actual authority-medium attachment or destructive VM operation. |
| **D4-43F** | Approve checkpoint-free Windows planning; retain existing resource limits and the one-active-guest restriction; normalize operative accounting to exact bytes or explicit binary units; investigate a source-state-preserving sequential clone method at the planning level; do not execute a clone, increase the resource budget or substitute reinstall for V-H(6). |
| **D4-43G** | Record the D4-42 independent amendment dispositions; prepare complete exact replacement wording where required; defer substantive governing adoption and B-7; retain the legacy-token reconciliation procedure as a nonoperative proposal requiring separate named authority. |
| **D4-43H** | Retain all existing holds on persistent provisioning, execution, media acquisition, calibration, implementation transfers, formal Gate B execution, AU-9, Gate C and Work Package 2; no additional paid expenditure; another independent review is required before further authority. |

**Holds:** AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD. Persistent provisioning and
execution, media acquisition, authority-medium attachment, clone, calibration, operative reconciliation, transfers,
governing amendment adoption and paid expenditure are NOT AUTHORIZED. No operative persistent or AU-9 record is
created.

---

## Approved decision (owner, 2026-12-12): D4-44 WP1 Gate B consolidated bounded corrective work (D4-43-IR-01…03)

**Status: APPROVED by the owner** (all ten D4-44 decisions, owner assignment "D4-44 Consolidated Bounded Corrective
Work Assignment", §1 and §6). These are owner-approved decisions, not builder recommendations.
- **Identifier:** D4-44 was confirmed unused before recording; it appears nowhere in the repository.
- **Where recorded:** by the builder (Claude Code), on branch `phase-4-gate-b-feasibility` only.
- **No governing-branch change** is authorized by D4-44.

**Starting state verified.**
- Feasibility branch `99aae3369a540a7794a44ed19986c3358f7345fe`: local equals published, and the tree is clean.
- D4-43 final executable `b3307f4d0a3b41e50852ad6c6971c15bcbbf3d6d`; applicable targeted hosted execution
  `293b0e6839cea80777d25ada7102eb95c19b47e4`.
- `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`.
- `main` and the Phase 3 reference `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`; Phase 2 reference
  `76adf06d53ca4d1af8faa76b61bdbd535c971cac`.
- Contract `5cfb0b4df6cf244950d6dca52715ffd5c30504b5` and plan Revision 6 `709da2cc181caf8d3245a29c8bed557a866ebf60`
  are present.

**Basis.** The independent (Codex) D4-43 corrective work review of 2026-12-12, preserved unaltered as
[`PHASE-4-WP1-GATE-B-D4-43-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-43-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md).
- **Identity:** SHA-256 `5e29757ee35b611f2a77751bd0df33f2b8a8a882fc8841e3bbe4ffbbb0e96e62`, 42,910 bytes. Git text
  conversion is unset (`-text`).
- **Source:** the original was not at the requested
  `F:\Claude\GenealogyArchiveSystem\Gate-B-D4-43-Independent-Corrective-Work-Review.md`. Codex wrote it to its outputs
  directory (review §9), and the byte-identical original was preserved from there.
- **Verdict:** **REVISIONS REQUIRED**. Architecture C: **RETAIN WITH SPECIFIED CONDITIONS**. Engineering gate:
  **CONTINUE** with bounded corrections.
- **Findings:** 54 total: 38 CLOSED, 13 PARTIALLY CLOSED, 3 OPEN (D4-43-IR-01, -02 and -03, all MAJOR). No previous
  closure reopened.

Retained report identities:

| Report | SHA-256 | Bytes |
|---|---|---|
| D4-42 review | `30880f88baf9f0683c6a472c7e896e63db9ed43649947a65b85d1534f0f1e072` | 39,291 |
| D4-43 consolidated builder report | `8e0147d1b5566cffb5905621f2f9ace7ff0fbafa9148697286cb60d6b496a233` | 74,012 |
| D4-41 review | `68da2431e6c08f3334d10f2a76dd0648ca466c2ee1be073f279b525749da6feb` | |
| D4-42 interim report | `2cd7089e82e1b3862ea545dd71f536fc772efff218cb527af8a0879af5c1216c` | 16,436 |

| Part | Decision (owner-approved text, summarised from the assignment §6) |
|---|---|
| **D4-44A** | Accept the D4-43 independent REVISIONS REQUIRED verdict; retain Architecture C with the specified conditions; accept the 38 independently closed findings; preserve the 13 partially closed findings and their remaining obligations; recognize D4-43-IR-01, -02 and -03 as the three new open findings; accept the source-level closure of GAS-P4-033; preserve the historical INVALID observations. |
| **D4-44B** | Accept the cumulative 169-original-ZIP archive reconciliation (2,221,943,938 bytes), the five incomplete D4-43 infrastructure artifact classifications and the independently established provenance of the supplementary final-head artifact 16497819777; preserve the exact D4-43 independent report; no further owner-side preservation of the D4-43 cohort is required. |
| **D4-44C** | Authorize bounded correction of D4-43-IR-01 (privileged Windows application-directory admission) using the existing native trust and protected-creation mechanisms. |
| **D4-44D** | Authorize bounded correction of D4-43-IR-02 (evidence completeness and retention) using an independently approved authenticated schedule and retention contract. |
| **D4-44E** | Authorize bounded correction of D4-43-IR-03: enforce the stricter of governing and authenticated resource limits; require complete attributable discovery and fail-closed inventory handling. |
| **D4-44F** | Authorize discriminating local and synthetic controls, ordinary regression and guarded preparation. No dedicated GAS-P4-033 shakedown; no repeated W16 lifecycle shakedown; any additional hosted shakedown requires material justification and separate owner authorization; no additional paid usage. |
| **D4-44G** | Approve the individual governing amendment recommendations of the assignment (§47) and the exact independent B-3, C and D wording (§48–§50); prepare a successor Revision 5 proposal for verification; defer formal incorporation into governing baselines; defer B-7 adoption. |
| **D4-44H** | Authorize read-only preparation of the owner verification procedure for authoritative GitHub variable writers, credential context, the protected GitHub client and host operators. No live authority creation or settings changes. |
| **D4-44I** | Retain the existing hardware and resource limits (140 GiB ceiling, 30 GiB floor, one active guest); defer clone execution, resource purchases and Windows stalled-copy calibration; preserve the conditional differencing-disk option without commissioning another extensive clone investigation. |
| **D4-44J** | Retain all persistent-operation, implementation-transfer, AU-9, Gate B, Gate C and Work Package 2 holds; require independent review of the three corrections before further operational authority. |

**Holds:**
- AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD.
- NOT AUTHORIZED:
  - persistent provisioning, enrolment, recording, resume, export and cleanup;
  - media acquisition;
  - authority-medium attachment;
  - clone;
  - storage purchase;
  - calibration;
  - operative legacy reconciliation;
  - transfers;
  - governing amendment adoption;
  - live GitHub variable or permission changes;
  - paid expenditure.
- No operative persistent or AU-9 record is created.

---

## Approved decision (owner, 2026-12-13): D4-45 WP1 Gate B preparation-control simplification and corrective work (D4-43-IR-01…03, D4-44-IR-01…02)

**Status: APPROVED by the owner.** All eleven D4-45 decisions were approved in the owner assignment "D4-45 Consolidated
Preparation-Control Simplification and Corrective Work Assignment" (§1 and §5). They are owner-approved decisions, not
builder recommendations.
- **Identifier:** D4-45 was confirmed unused before recording; it appeared nowhere in the repository.
- **Where recorded:** by the builder (Claude Code), on branch `phase-4-gate-b-feasibility`.
- **Governing branch:** the only governing-branch action authorized is the separate documentation-only Revision 5
  incorporation of D4-45I (CP-07).

**Starting state verified (2026-12-13).**
- Feasibility branch `c92786e41b3620961a20f8166cd04ede51022e43`: local equals published, the tree is clean and it
  tracks `origin/phase-4-gate-b-feasibility`.
- D4-44 final executable commit `d8be3418ed6397f044fb5c916ddfc85d010a7022`.
- `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` (unchanged).
- The local `main` divergence is left in place.

**Basis.** The independent (Codex) D4-44 corrective work review of 2026-12-13 of `c92786e`, preserved unaltered as
[`PHASE-4-WP1-GATE-B-D4-44-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-44-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md).
- **Identity:** SHA-256 `475712c5b53251023f6771a4eb48735bb5c57c3232ee1f6299b01bdcc911c0d3`, 43,615 bytes, LF line
  endings. Git text conversion is unset (`-text`).
- **Source:** the reviewer wrote it to its writable outputs directory,
  `C:\Users\Robert B. Andrews\Documents\Codex\2026-12-07\files-pasted-by-the-user-genealogy\outputs\Gate-B-D4-44-Independent-Corrective-Work-Review.md`,
  because F: was outside its writable roots. It was preserved byte-identically from there.
- **Verdict:** **REVISIONS REQUIRED**. Architecture C: **RETAIN WITH SPECIFIED CONDITIONS**. Engineering continuation:
  **SIMPLIFY** the affected preparation boundaries and continue bounded correction.
- **Findings:** 56 in total:
  - 38 CLOSED;
  - 16 PARTIALLY CLOSED, now including D4-43-IR-01, -02 and -03;
  - 2 OPEN: D4-44-IR-01 and D4-44-IR-02, both BLOCKING.

  No previous closure reopened.

Retained report identity: the D4-44 consolidated builder report
(`F:\Claude\GenealogyArchiveSystem\Gate-B-D4-44-Consolidated-Corrective-Work-Report.md`) is 36,311 bytes, SHA-256
`78d591c71590294016da5644d2d6adcb71f67f8c48f2fc06f00c4f50e4fbfae6`, re-verified 2026-12-13.

| Part | Decision (owner-approved text, summarised from the assignment §5) |
|---|---|
| **D4-45A** | Accept the D4-44 independent REVISIONS REQUIRED verdict; retain Architecture C with the specified conditions; accept the finding register (56 total: 38 CLOSED, 16 PARTIALLY CLOSED, 2 OPEN; none reopened); accept the recommendation to simplify the affected preparation controls and continue bounded correction. |
| **D4-45B** | Accept CP-04 ordinary regression and guarded preparation verification, and the CP-06 archive and records reconciliation. Preserve all historical classifications, including incomplete artifacts and unsuccessful preservation attempts. No dedicated repetition of already sufficient observations. |
| **D4-45C** | Authorize correction of D4-43-IR-01's remaining overlapping-directory and final-permission defect. |
| **D4-45D** | Authorize correction of D4-43-IR-02's remaining evidence continuity, attempt completeness and provenance defects. Prefer a small immutable authoritative attempt record. Explicitly defer unnecessary cross-generation continuation complexity where a conservative refusal preserves evidence and does not weaken the governing requirements. |
| **D4-45E** | Authorize correction of D4-43-IR-03's remaining storage inventory, attributable absence, operation binding and transition-adjacency defects. |
| **D4-45F** | Authorize correction of D4-44-IR-01: an authenticated provision-stage representation that permits unprovisioned guests and grants zero recorder privileges. |
| **D4-45G** | Authorize correction of D4-44-IR-02: exact equivalence between the independently verified preservation population and the authorized deletion population. |
| **D4-45H** | Authorize a concentrated preparation-control complexity review before substantive implementation. Require discriminating tests of complete production compositions; do not respond to composition defects merely by adding isolated validators and Boolean checks. If the next independent review identifies continuing fundamental stage or scope inconsistencies, escalate to a concentrated preparation-control subsystem design review before another routine corrective cycle. |
| **D4-45I** | Authorize formal incorporation of the independently verified Revision 5 amendments into the applicable governing documents, as a separate documentation-only action. Preserve B-7 deferral, D-8 outstanding requirements and all operational authorization holds. No additional substantive amendment. |
| **D4-45J** | Authorize refinement of the read-only owner trust-boundary verification procedure and preparation of the noncircular enrolment evidence procedure. Actual owner trust verification, credential creation or change, permission changes and operative enrolment remain separately authorized. |
| **D4-45K** | Preserve all existing operational holds, resource limits, expenditure restrictions and deferred obligations. No persistent operation is authorized. |

**Archive reconciliation accepted (D4-45B; verified read-only 2026-12-13).**
- The cumulative archive `F:\Claude\GenealogyArchiveSystem\Gate-B-Shakedown-Archive` holds 184 original ZIPs,
  2,404,000,446 bytes.
- The D4-44 cohort is 15 originals, 182,056,508 bytes: 3 guarded preparation helpers and 12 ordinary CI report ZIPs,
  with 6 internal checksum entries, 2,088 ordinary report members and 1,008 testsuite XML files. All 15 were verified
  by the reviewer.

Preservation CSVs (all retained):

| CSV | Bytes | SHA-256 | Result |
|---|---|---|---|
| `preservation-D4-44-20261212-154329-879.csv` | 920 | `96b240e7f7e22dbb158ea51467a083be2c0503e832ba0c8a20d8fd74474ed0bc` | unsuccessful: 1 ERROR, 5 METADATA_ERROR |
| `preservation-D4-44-20261213-055501-624.csv` | 920 | `716277cf316ba9f344a682ae637e79ecedbb11d332543a93a21ebedc56a5061a` | unsuccessful: same classification |
| `preservation-D4-44-20261213-060107-241.csv` | 5,860 | `cf4e4c191228eeaa178c36716974e1ba53aca63ac6bd56734abe61be2f881703` | successful: 15 rows |

The two retained partial downloads of artifact 16600154921 (20,447,232 and 53,641,216 bytes) are not originals.

**Holds:**
- Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED CONDITIONS.
- AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD.
- Implementation transfer DEFERRED; persistent operations NOT AUTHORIZED.
- Actual owner trust verification separately authorized; credential and permission changes, actual enrolment,
  retention and destructive cleanup NOT AUTHORIZED.
- Windows clone and real stalled-copy calibration DEFERRED; additional paid expenditure NOT AUTHORIZED.

---

## Approved decision (owner, 2026-12-13): D4-46 WP1 Gate B independent record preservation, Revision 5 governing placement and concentrated design-review escalation

**Status: APPROVED by the owner.** All eight D4-46 decisions (A–H) were approved in the owner assignment "D4-46
Assignment 1 — Independent Record Preservation and Revision 5 Governing Incorporation" (§1 and §4). They are
owner-approved decisions, not builder recommendations.
- **Identifier:** D4-46 was confirmed unused before recording; it appeared nowhere on either published branch.
- **Where recorded:** by the builder (Claude Code), on branch `phase-4-gate-b-feasibility`.
- **Governing branch:** a separate documentation-only incorporation commit on `phase-4` (D4-46D–E), kept apart from
  this feasibility record.
- **Assignment 3** (the concentrated subsystem design review) is on HOLD and will be released separately.

**Starting state verified (2026-12-13).**
- Feasibility `c2c916c336df5220f420e352ebe33c8e6842268d`: local equals published, the tree is clean.
- D4-45 final executable commit `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`.
- `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` (the required governing starting commit; unchanged).
- Accepted Phase 3 `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`; Phase 2 `76adf06d53ca4d1af8faa76b61bdbd535c971cac`.
- Local `main` (36 ahead) and local `phase-4` (1 behind) are left in place.

**Basis.** Two independent (Codex) records, preserved byte-identically (Git text conversion unset, `-text`) from the
owner-supplied copies in `F:\Claude\GenealogyArchiveSystem`:

| Preserved as | Bytes | SHA-256 |
|---|---:|---|
| [`PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-45-INDEPENDENT-CORRECTIVE-WORK-REVIEW.md) | 44,352 | `db38538ca856c7fb499086232ca147f73946d018130c3c29eaf0db816e25471f` |
| [`PHASE-4-WP1-GATE-B-D4-45-REVISION-5-GOVERNING-INCORPORATION-PROPOSAL.md`](PHASE-4-WP1-GATE-B-D4-45-REVISION-5-GOVERNING-INCORPORATION-PROPOSAL.md) | 31,987 | `0612a1471fe91eb0979a87ab1e8265a397e77e6a059784d884268af57ef952b9` |

- **Verdict:** **REVISIONS REQUIRED**. Architecture C: **RETAIN WITH SPECIFIED CONDITIONS**. Engineering continuation
  (D4-45H): **CONCENTRATED PREPARATION-CONTROL SUBSYSTEM DESIGN REVIEW REQUIRED**.
- **Findings:** 59 in total: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN. No new independent finding; none reopened.
  Zero OPEN does not remove outstanding blocking conditions.
- **Independent package dispositions:**

  | Package | Disposition (from the preserved review) |
  |---|---|
  | CP-00 | ACCEPT WITH NONBLOCKING FINDINGS (realized composition requires D4-45H escalation) |
  | CP-01 | ACCEPT |
  | CP-02 | REVISIONS REQUIRED |
  | CP-03 | REVISIONS REQUIRED |
  | CP-04 | ACCEPT (stage incompatibility correction and manufactured provision boundary) |
  | CP-05 | REVISIONS REQUIRED (overall lifecycle composition) |
  | CP-06 | ACCEPT WITH NONBLOCKING FINDINGS |
  | CP-07 | ACCEPT the stop |
  | CP-08 | ACCEPT WITH NONBLOCKING FINDINGS (prepared procedures) |
  | CP-09 | ACCEPT (records and independently verified original archive) |

| Part | Decision (owner-approved text, summarised from the assignment §4) |
|---|---|
| **D4-46A** | Accept the D4-45 independent verdict REVISIONS REQUIRED; retain Architecture C with specified conditions; accept the complete 59-finding reconciliation (43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN; no new, none reopened). Zero OPEN findings does not remove outstanding blocking conditions. |
| **D4-46B** | Accept the independently verified ordinary regression (L16 882, L18 882, W16 892, W18 892; 3,548; zero failures, errors or skips) and guarded preparation within its verified scope. Preserve the distinction between fully passing executable-equivalent guarded run 49091443915 and published-head guarded run 49094502309, whose Linux preparation completed 760 Java checks before a subsequent Maven Central HTTP 429 failure; the published-head run is not entirely green. Accept the archive: 214 original ZIPs, 2,650,646,912 bytes; D4-45 addition 30 originals, 246,646,466 bytes. Preserve all adverse classifications. No additional workflow runs are authorized. |
| **D4-46C** | Invoke the D4-45H escalation: CONCENTRATED PREPARATION-CONTROL SUBSYSTEM DESIGN REVIEW REQUIRED. No routine corrective cycle; no corrective implementation until the subsystem design is independently reviewed and separately accepted. Assignment 3 is released separately. |
| **D4-46D** | Approve the complete independent Revision 5 governing incorporation proposal: mixed incorporation into the Architecture C boundary contract and Gate B plan; the dedicated execution-prerequisites supplement; exact substantive wording and consequential consistency edits; the canonical field name `effect_owner_process_id`; attribution-only `effect_owner_started_at`; the associated legacy-token, field-consistency and exact compare-and-set wording; all cross-references and placements. Governing documentation approval only — not schema change or implementation. |
| **D4-46E** | Authorize incorporation on the exact published governing baseline and ordinary publication of the approved documentation, subject to the publication controls. No transfer of feasibility implementation, scripts, tests, migrations or tooling; no merge into main; no acceptance tag. Independent documentation verification and owner acceptance remain required. |
| **D4-46F** | Accept the owner trust procedure within its preparation scope. Adopt credential model A for future narrowly authorized admission-only observations with demonstrated exclusive owner custody, and model B for future evidence-bearing recording and independently approved retention, subject to verification of actual compatibility and separation; defer model C. Accept the witnessed noncircular enrolment procedure as a design foundation; require immutable, independently verifiable receipt binding before enrolled recording authority is issued and consumed. No actual trust observation, credential creation or testing, permission change or enrolment is authorized. |
| **D4-46G** | Require the future concentrated subsystem design to establish: safe interrupted or abandoned provisioning; durable attempt authorization before evidence-producing effects; immutable enrolment binding; exact authority and resource admission at commitment points; cross-scope evidence custody; independently approved durable preservation; accountable resource retirement; explicit handling of direct and indirect destructive effects; safe interruption and recovery or separately authorized closeout. Not implemented or designed under Assignment 1. |
| **D4-46H** | Preserve all existing operational, capacity, expenditure and implementation-transfer holds. |

**Continuation decisions (owner-approved, 2026-12-13; D4-46 Assignment 1 completion instructions).** All fourteen
D4-46 decisions (A–N) are approved; I–M resolve the stop conditions of the first Assignment 1 report
(`Gate-B-D4-46-Assignment-1-Governing-Incorporation-Report.md`, 22,188 bytes, SHA-256 `a5f8447d…f100f`).

| Part | Decision (owner-approved text, summarised) |
|---|---|
| **D4-46I** | Option B. Replace `<five fields>` with `<token fields>` in contract T-1, T-4 and T-6. The placeholder denotes the complete token field population; all six defined fields participate in the atomic operations and exact comparisons, never a subset. Preserve canonical identity in `effect_owner_process_id`, attribution-only `effect_owner_started_at`, legacy compatibility and atomic set/clear. No schema, migration or implementation. |
| **D4-46J** | Option A. Replace the obsolete process-identity portion of contract §12 Proof 2 (f) Setup with the exact approved wording; preserve every unrelated (f) requirement. Inspect Proof 2 (q) for obsolete process-start assumptions and record the disposition; do not silently rewrite it. |
| **D4-46K** | Option B. Advance the contract to **Draft 8** and the Gate B plan to **Revision 7**. Draft 7 (`5cfb0b4df6cf244950d6dca52715ffd5c30504b5`) remains the historical Gate A baseline (D4-33); Gate A remains in effect; Architecture C remains retained with its specified conditions; independent verification and owner acceptance of the amended documentation are pending; no Gate B acceptance or operational authority is granted. Correct the "unchanged since `5cfb0b4`" statements. |
| **D4-46L** | Option A. Approve the plan §5.6 placement "Cases (a) and (k): Applicable legacy artifact launches require the AU-6 checks in §10." after the Proof 1 case table and before **Invalid.**; no further wording. |
| **D4-46M** | Option C. One-time ordinary publication of the two D4-46 Assignment 1 documentation commits with the `[skip ci]` commit-message marker, after verification that it applies and bypasses no protection or required check. No general skip policy; no dispatch, workflow, setting or permission change. |
| **D4-46N** | Option A (owner-approved 2026-12-14). Resolves blocker B-1 of the final Assignment 1 report (§24). Contract §9.1: "**New columns:** five." becomes "**New columns:** six.", agreeing with the six §5.4 token fields (`effect_owner_instance`, `effect_owner_host`, `effect_owner_pid`, `effect_owner_started_at`, `effect_owner_process_id`, `effect_interval_id`). Count only; no new field, schema, migration, test or implementation. |

**Assignment 2 decisions (owner-approved, 2026-12-14; D4-46 Assignment 2 bounded documentation correction).** All
nineteen D4-46 decisions (A–S) are approved. The independent Assignment 2 governing incorporation review is preserved
byte-identically at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md)
(28,695 bytes, SHA-256 `21753e826320095feb591405b4ab87401ee8740bebc65e36dfe8db6c2e6e5ec7`); it governs its findings.

| Part | Decision (owner-approved text, summarised) |
|---|---|
| **D4-46O** | Accept the Assignment 2 independent review and its **REVISIONS REQUIRED** verdict. Accept the feasibility administrative record at `d135192779c055346f86524c59bc54898d6741cc` within its reviewed scope. Withhold governing acceptance of `4aae551b05fb1edaa5f9cbb87c39328835c43353`. Preserve the exact report. No engineering or operational acceptance. |
| **D4-46P** | Adopt the exact independent DOC-01 closure wording and the four comparison-predicate corrections (T-1, T-4, T-6 row lock, T-6 update). Preserve T-3 and all unrelated authority, eligibility, locking, transaction, isolation and refusal requirements. Documentation only. |
| **D4-46Q** | Option A. Correct DOC-02 and DOC-03 alongside DOC-01. Accept DOC-04 and DOC-05 as observations with no correction. |
| **D4-46R** | Authorize the bounded documentation-only correction and ordinary fast-forward publication, with a new one-time `[skip ci]` marker on the two resulting commits only. No general skip policy. |
| **D4-46S** | Require focused independent Codex re-verification of the incremental changes and of DOC-01 to DOC-03 closure. Owner governing acceptance and explicit Assignment 3 release remain separately required. |

Builder corrections are in governing commit `b2cbd5836e9a761e9a971c76abb035cea06a5740` (parent `4aae551`); the documentation findings register is in
[`issues.md`](issues.md) ("D4-46 Assignment 2 documentation findings").

**Assignment 2 conclusion and Assignment 3 release (owner-approved, 2026-12-14).** All twenty-two D4-46 decisions (A–V)
are approved. The final focused independent re-verification, verdict **ACCEPT**, is preserved byte-identically at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md)
(blob `10a7686d2b1cbfbfc80eddd747160008ba14c28c`, 14,476 bytes, SHA-256
`2612232417c589bb43f6c140616743279885f8f725c049122ada39abd7f19116`). The durable acceptance record is
[`PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md`](PHASE-4-WP1-GATE-B-D4-46-GOVERNING-ACCEPTANCE-RECORD.md).

| Part | Decision (owner-approved text, summarised) |
|---|---|
| **D4-46T** | Accept the final focused independent verdict of ACCEPT and independent closure of DOC-01, DOC-02 and DOC-03; preserve the report; conclude Assignment 2. |
| **D4-46U** | Formally accept governing commit `b2cbd5836e9a761e9a971c76abb035cea06a5740` and feasibility administrative commit `d36e32485e6d6a46ff6fad11598bda9b73cc21a7`. The corrected Draft 8 contract, Revision 7 plan and exact execution-prerequisites supplement are the governing baseline for Assignment 3. No Gate B, engineering or operational acceptance. |
| **D4-46V** | Explicitly authorize Assignment 3, the concentrated preparation-control subsystem design review (D4-45H, D4-46C), with documentation-only records and proposed design deliverables. No corrective implementation. Assignment 4 (independent design review) not yet commissioned. |

**Holds:**
- Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED CONDITIONS; D4-45 engineering REVISIONS REQUIRED;
  D4-45H escalation REQUIRED.
- AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD.
- Implementation transfer DEFERRED; persistent operations NOT AUTHORIZED; corrective implementation NOT AUTHORIZED.
- Actual trust verification, credentials, enrolment, retention and cleanup NOT AUTHORIZED.
- Windows clone and real stalled-copy calibration DEFERRED; additional paid expenditure NOT AUTHORIZED.
- Revision 5 documentation incorporation authorized (D4-46D–E); independent verification and owner acceptance pending.
- Superseded on 2026-12-14 by D4-46T–U: corrected governing commit `b2cbd58` OWNER ACCEPTED; Assignment 2 complete;
  Assignment 3 AUTHORIZED, DESIGN ONLY (D4-46V).

**Assignment 3 design completion (2026-12-14; status record, not an owner decision).** The proposed concentrated
preparation-control subsystem design (D4-45H, D4-46V) is complete at
[`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md).
Its exact identity is recorded in the readiness inventory §11 and in the Assignment 3 report.

- **Content.** The design recommends Alternative B, closed-scope succession. It defines 14 provisional owner decisions, SD-DEC-01 to SD-DEC-14. These are **not** D4 decisions and none is approved. It proposes **no** governing amendment.
- **Status.** The design is **PROPOSED — NOT APPROVED FOR IMPLEMENTATION**, and it has not been independently reviewed.
- **Pending.** Assignment 4 (independent design review) is PENDING and not yet commissioned. Owner design approval is PENDING.
- **Unchanged.** Corrective implementation remains NOT AUTHORIZED. Engineering dispositions are unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN. No readiness credit and no operational authority change follow from the design.

**Assignment 4 conclusion and Assignment 5 release (owner-approved, 2026-12-16): D4-46W to D4-46AH.** The owner
approved every recommendation for D4-46W through D4-46AH. The Assignment 4 independent concentrated subsystem design
review (Codex, verdict **REVISIONS REQUIRED**) is preserved byte-identically at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md)
(blob `9907758acca85eac1cf1da27e3adbb3bb50aa4f6`, 61,561 bytes, SHA-256
`934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`, text conversion unset). It governs its seven
design findings, D4-46-SD-IR-01 to SD-IR-07 (5 BLOCKING, 2 MAJOR). These are a design-finding population separate
from the 59 engineering findings. The Assignment 5 commission, with its completion checklist C01–C46, is preserved at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md)
(blob `5a0aca8c05addf212d956d732d12c10a7e54a2f5`, 68,270 bytes, SHA-256
`b53e7566b424619e420c1f866b903cd4c1a9565bc024ec2ca0d153ee40251cba`).

| Part | Decision (owner-approved text, summarised; the preserved commission §5 holds the full text) |
|---|---|
| **D4-46W** | Accept the Assignment 4 independent verdict of **REVISIONS REQUIRED** and all seven design findings. Accept Assignment 3's published administrative and deliverable population (`cb6faed`, `bbbf209`) within its independently verified scope. **Withhold** acceptance of the proposed design as an implementation specification. Engineering register unchanged. |
| **D4-46X** | Use independently closed scopes as the candidate design basis. **Require:** one discoverable, durable and authoritative scope history; complete predecessor validation before any successor provisioning effect; no adoption of previous attempts, authority, guests or resources; continuing independent custody of previous evidence; a single authoritative scope index using existing mechanisms where practical. A bounded staged campaign index may be proposed if necessary, without unnecessary orchestration infrastructure. **Clarifies D4-45D:** closed-scope succession may be designed; cross-generation continuation remains prohibited. No governing amendment authorized or considered necessary. |
| **D4-46Y** | Launch activation: final mechanism selection **deferred**. Evaluate (A) separately authenticated guest-visible activation after durable attachment settlement and (B) start as the activation boundary with enforceable exclusion of all premature guest access and stale-medium paths; recommend one complete, enforceable mechanism. A per-launch medium remains a candidate, not an approved mechanism. |
| **D4-46Z** | Authority freshness and expiry. **Require** reconfirmation of exact authority before designated effects and at a finite, enforced freshness deadline covering all remaining effects. On expiry, withdrawal, indeterminate owner state or verification failure, no further effect may begin. An already initiated effect may be observed through terminal settlement; that does not authorize another effect. **Deferred:** numerical selection of the freshness interval, the admission margin and the maximum duration of individual effects (justified bounds to be proposed). Empirical observations may corroborate an enforceable bound but cannot substitute for one. The original two-hour admission margin is **not approved**. |
| **D4-46AA** | Unresolved evidence and scoped retirement. Default to **retaining** unresolved evidence sources. An exceptional retirement acknowledgement must identify the exact source, the affected attempt, the known preserved population, the remaining uncertainty and the irreversible consequences. Enumerated local exports and media may be retired only after continuing independent custody is established through each applicable source-removal boundary. Shared history and outstanding obligations are preserved until verified final closeout. |
| **D4-46AB** | Checkpoints and Saved state. Design the minimum preparation lifecycle **without Linux checkpoints**; preserve all existing proof requirements; checkpoint-dependent operations stay deferred until separately authorized empirical verification. Saved-state resume remains **prohibited**; unexpected Saved state must cause safe refusal; Saved-state discard remains **deferred** until its exact identity, evidence implications, irreversible effects and host behaviour are established and separately approved. |
| **D4-46AC** | Provision recovery. Design a **separate provision-only retirement authority** requiring positive resource attribution, exclusive recovery ownership and affirmative settlement of outstanding effects. Name, path and creation-time similarity alone never authorize deletion. Ambiguous resources stay preserved pending separately authorized resolution. Provision recovery remains a **prerequisite** before live admission-only authority can be used. |
| **D4-46AD** | Enrolment receipt binding. Bind the exact witnessed enrolment receipt and VM/machine identity into owner-approved recording authority **before issuance**; verify the immutable association at host admission, guest admission and export; preserve the exact receipt bytes independently. No evidence-bearing authority while the association remains unverified. |
| **D4-46AE** | Final closeout and journal recovery: final mechanism selection **deferred**. Specify an independently durable final-closeout record surviving retirement of workspace records; the exact ordering of preservation, retirement, lock release and final acknowledgement; one unambiguous `workspace.id` policy; exclusive recovery ownership; one authoritative journal commitment contract; additive correction records that cannot erase historical evidence or conceal unsettled execution. Recommend precise final decisions; the builder does not approve its own recommendations. |
| **D4-46AF** | Future implementation granularity: one coordinated future corrective implementation assignment, with internal package milestones and an independent review of the complete production composition. Development methodology only; **does not authorize implementation**. |
| **D4-46AG** | Authorize **Assignment 5**: one concentrated design revision addressing all seven design findings (canonical contracts, complete schemas, worked end-to-end traces, revised lifecycle models, discriminating tests, updated owner-decision recommendations, exact independent report preservation, documentation-only repository changes), and the bounded documentation publication of its §24 (two `[skip ci]` commits, ordinary fast-forward; no later commit or workflow). |
| **D4-46AH** | Approve **focused independent re-verification** as the next review stage, covering all seven design findings and affected dependencies without repeating unaffected Assignment 4 portions. **Assignment 6 requires a separate explicit release** after owner assessment of Assignment 5. Implementation approval remains contingent on successful re-verification, resolution of outstanding owner decisions, explicit acceptance of the exact revised design and separate implementation authorization. |

**Status after D4-46W–AH:**
- Original Assignment 3 design: NOT ACCEPTED FOR IMPLEMENTATION. Assignment 3 administrative population: ACCEPTED
  WITHIN REVIEWED SCOPE. Assignment 4: OWNER ACCEPTED — REVISIONS REQUIRED.
- Design findings SD-IR-01 to SD-IR-07: accepted, open, awaiting the Assignment 5 revision and Assignment 6
  re-verification. Engineering register unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).
- Deferred mechanism decisions (activation, freshness numbers, final closeout, journal recovery): PENDING.
- Assignment 5: AUTHORIZED, DESIGN ONLY. Assignment 6: HOLD PENDING EXPLICIT RELEASE.
- Unchanged holds: Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED CONDITIONS; corrective implementation NOT
  AUTHORIZED; AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD; persistent operations NOT
  AUTHORIZED; implementation transfer DEFERRED; actual trust, credentials, enrolment, recording, export, retention and
  cleanup NOT AUTHORIZED; clone and real stalled-copy calibration DEFERRED; additional paid expenditure NOT
  AUTHORIZED.

**Assignment 5 design revision (builder record, 2026-12-16; no owner decision):**
- [`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md)
  is replaced by **Revision 2**, a complete integrated proposal: **PROPOSED — NOT APPROVED FOR IMPLEMENTATION**.
  Revision 1 (blob `1c8b8ab3`) remains in Git history. Traceability:
  [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-TRACEABILITY.md)
  (not normative).
- Builder recommendations, **none approved**: two-medium launch activation (Alternative A, RD-01); OS executor lock
  with per-effect delegation and recovery under fresh authority (RD-05, RD-06); freshness W_obs 600 s, W_des 120 s,
  initiation deadline 30 s, guest epoch 1,800 s (RD-02); computed admission margin replacing the unapproved 2-hour
  margin (RD-03); per-effect duration limits (RD-04); one authoritative hash-chained journal as the commit history and
  scope index with owner head pins and additive correction (RD-09, RD-12); adjacent targeted custody re-verification
  before each source removal (RD-08); final closeout with destination handoff and survivor, removing `workspace.id`
  last (RD-07, RD-10); cumulative bounds (RD-11); WMI creation tag attribution (RD-13); closeout stage and new
  operations (RD-14). No governing amendment is proposed.
- Builder disposition for each of SD-IR-01 to SD-IR-07: DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT
  RE-VERIFICATION. No design or engineering finding is closed. Engineering register unchanged: 43 / 16 / 0 (59).
- Assignment 6: HOLD PENDING EXPLICIT RELEASE.

### D4-46AI–AT — Assignment 6 accepted; Revision 3 directions; Assignment 7 authorized (owner-approved, 2026-12-16)

The Assignment 6 focused independent re-verification is preserved byte-exactly at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-6-FOCUSED-INDEPENDENT-SUBSYSTEM-DESIGN-REVERIFICATION-REPORT.md)
(50,487 bytes, SHA-256 `aaebcf91f1e66e82daf921f742dbecd3e32748c9953e6b279a6986b68322607d`, text conversion unset).
Its verdict is REVISIONS REQUIRED. The Assignment 7 commission is preserved at
[`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-COMMISSION.md).
It was received as segmented pastes; its preservation note states the limitation.

| Part | Decision (owner-approved text, summarised; the preserved commission §6 holds the full text) |
|---|---|
| **D4-46AI** | Accept the Assignment 6 verdict **REVISIONS REQUIRED**: seven design findings PARTIALLY CLOSED (5 residual BLOCKING, 2 residual MAJOR); no new finding IDs; engineering dispositions unchanged; the review's administrative conclusions accepted within their reviewed scope; the stated limitation on the original Assignment 5 commission provenance accepted. Preserve the exact report. Revision 2 is **not accepted** for implementation. |
| **D4-46AJ** | Retain Architecture C with its specified conditions and closed-scope succession as the candidate design. Revision 3 must **consolidate** mechanisms and resolve composition contradictions rather than routinely expand the design. General cross-generation continuation stays unauthorized. |
| **D4-46AK** | (RD-01) Prefer **authenticated epoch commitment** as the candidate guest-visible activation boundary; classify later physical attachment settlement separately as a host custody and recovery fact. Require a coherent contract for guest-observable authorization, replay prevention, exact identity, expiry, launch interruption, phase ownership, terminal attempts and host attachment recovery. Final mechanism selection **deferred**. |
| **D4-46AL** | (RD-05, RD-06, RD-13) Prefer eliminating unnecessary delegation. Approve as **conditional design policies**: fresh reconcile-only recovery authority; exclusive recovery ownership; affirmative task finality; positive resource attribution; separate authorization of later ordinary effects. Final lock, delegation and creation-attribution mechanisms **deferred** pending corrected design and empirical verification. A missing process, missing job, timeout or unchanged resource is never sufficient proof of finality. |
| **D4-46AM** | (RD-02, RD-03, RD-04) Require the earliest applicable controlling deadline at actual effect initiation; conservative treatment of clock uncertainty; no new effect after expiry; a distinction between new effects and settlement of initiated ones; enforceable observation freshness and resource commitment. Approve the admission-margin **calculation methodology** (conditional) and candidate effect ceilings **for design purposes only**. Final numerical windows, initiation limits, duration limits and margins **not approved**. |
| **D4-46AN** | (RD-12) Require **fresh, strictly increasing owner-pinned authority for each separately authorized ordinary transition** in the minimum design. Preserve complete predecessor discovery. Quantify owner interactions for the complete lifecycle. No multi-transition authority optimization in the minimum design; any such optimization **deferred**. |
| **D4-46AO** | (RD-08) **Reject** adjacent verification of a single destination as sufficient for intentional source retirement. Require survivability of **one independent destination failure** during source retirement; prefer two independently verified retained copies in distinct failure domains, or a demonstrably equivalent protected arrangement. Apply this to evidence, adverse and incomplete exports, receipts, authoritative history and final closeout records. Failure-domain independence is never inferred from directories or volume labels. No storage purchase, evidence movement or operational retention authorized. |
| **D4-46AP** | (RD-07, RD-09, RD-10) Prefer an **enduring authoritative journal outside disposable workspace state from genesis**; evaluate eliminating authoritative journal transfer. Final journal and survivor mechanisms subject to independent review and owner selection. Workspace-marker removal approved **only conditionally**, after independently verified survival and safe final settlement; otherwise retain the marker and refuse incompatible operations. |
| **D4-46AQ** | (RD-11) Conditional **planning envelope** of 16 launches, 3 exports and 4 epochs: candidate bounds, not operational limits. Require exact cumulative accounting (retries, transient allocations, abandoned objects, journal growth, independent retention capacity, stricter authenticated limits). No operational feasibility credit. |
| **D4-46AR** | (RD-14) One authoritative conditional schema. Schedule-free provision uses `schedule=none-provision` with no schedule file or recording authority. Consistent `history-open` vocabulary. Exact stage-specific operation and authority bindings. Historical formats inspection-only. |
| **D4-46AS** | Authorize **Assignment 7**: one coordinated documentation-only Revision 3 (report preservation, decision record, corrected normative contracts, consolidation, corrected lifecycle traces, updated verification specifications) and the bounded publication of commission §27. No implementation or empirical operation. |
| **D4-46AT** | Require **focused independent re-verification** of Revision 3 against the seven findings, these decisions, the integrated lifecycle, affected dependent contracts and affected test specifications. **Assignment 8 is approved as the next stage but requires a separate explicit release.** Accepted historical engineering or archive verification is not repeated without a demonstrated dependency. |

**Status after D4-46AI–AT:**
- Design findings SD-IR-01 to SD-IR-07: **PARTIALLY CLOSED** (independent, Assignment 6); residual 5 BLOCKING,
  2 MAJOR. Engineering register unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59); D4-43-IR-02, D4-43-IR-03
  and D4-44-IR-02 remain design-inadequate; D4-44-IR-01 remains CLOSED within its historical scope.
- Revision 2: NOT ACCEPTED FOR IMPLEMENTATION. Assignment 7: AUTHORIZED — DOCUMENTATION ONLY. Revision 3: to be
  PROPOSED, pending independent review. Assignment 8: APPROVED AS NEXT STAGE — NOT RELEASED.
- RD-01 to RD-14: conditional directions as above; no final mechanism or numerical selection approved. E-1 to E-18:
  UNVERIFIED.
- Unchanged holds: Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED CONDITIONS; closed-scope succession
  RETAINED AS CANDIDATE; corrective implementation NOT AUTHORIZED; persistent operations NOT AUTHORIZED; AU-9 NOT
  AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD; implementation transfer DEFERRED; additional paid
  expenditure NOT AUTHORIZED.

**Assignment 7 design consolidation (builder record, 2026-12-16; no owner decision):**
- [`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md)
  is replaced by **Revision 3**, one integrated consolidation:
  - Status: **PROPOSED — NOT APPROVED FOR IMPLEMENTATION — PENDING INDEPENDENT RE-VERIFICATION**.
  - Revision 2 (commit `32f6a70`, blob `e5537629`) remains in Git history.
  - Traceability:
    [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-7-DESIGN-CONSOLIDATION-TRACEABILITY.md)
    (builder traceability; not normative; not a closure record).
- **Builder proposals following D4-46AJ–AR, none approved:**
  - authenticated epoch commitment with one epoch medium per epoch (RD-01);
  - in-process file effects and one effect host per transition, with E0/E1 lock ranges and a round-trip initiation
    gate (RD-05, RD-06);
  - one controlling deadline carried to the initiator as a budget, with detected late initiation; guest skew shortens
    the window (RD-02 to RD-04);
  - one pinned authority per ordinary transition: 17 issuances and 25 mandatory owner actions in the minimum lifecycle
    (RD-12);
  - two retention destinations in distinct failure domains, both verified at every source removal (RD-08);
  - an enduring journal outside the workspace with synchronous mirrors at both destinations, three-copy
    acknowledgement and no authority transfer (RD-09, RD-10);
  - conditional `workspace.id` removal (RD-07);
  - planning envelope 16 / 3 / 4 with revised cumulative accounting (RD-11);
  - one conditional schema, 14 families, `schedule=none-provision` (RD-14).

  No governing amendment is proposed.
- **Builder disposition for each of SD-IR-01 to SD-IR-07:** PROPOSED CORRECTION — PENDING INDEPENDENT
  RE-VERIFICATION. SD-IR-03 is submitted with its stated irreducible scheduling-delay residual, which is detected and
  not prevented.
- **Independent dispositions (unchanged):** all seven PARTIALLY CLOSED (Assignment 6). No design or engineering
  finding is closed. Engineering register unchanged: 43 / 16 / 0 (59).
- RD-01 to RD-14 remain owner selections. E-1 to E-19 (E-19 new: mirror destinations) remain UNVERIFIED.
- Assignment 8: APPROVED AS NEXT STAGE — NOT RELEASED.

---

## Administrative cross-reference (2026-12-18): D4-47 adopted on `phase-4`

**Administrative only (D4-46 Assignment 18).** This entry is not an owner decision, grants no authority, and
changes no entry above. The entries above remain accurate records of their historical state. The governing record
of D4-47 is the `phase-4` register, not this register.

- **Adopted governing authority.** The owner adopted **D4-47** (WP1 Gate B preparation, evidence-recording and
  attended-step authorization policy) on 2026-12-18. It was prepared under D4-46 Assignment 12 (2026-12-17) and
  corrected under Assignments 14 and 16 (2026-12-18). It was published by documentation-only adoption under
  Assignment 18.
- **Adopted governing commit.** `phase-4` `0c62130c23956580e04e30036a765219b2f94aed` (parent
  `b2cbd5836e9a761e9a971c76abb035cea06a5740`). The changed governing documents are `docs/PHASE-4-DECISIONS.md` (blob
  `25233c2c76f6a8c04aeb58c76c34d057a78234a0`), `docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 8 (blob
  `c6f2ac80b5eca77ebfd049f721f329cf8909e86c`) and `docs/PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` Revision 2 (blob
  `af274ffc5ae9e52620b6996da8134915c97a3959`). The Architecture C boundary contract is unchanged at Draft 8 (blob
  `e3982b9798b602009282358e2b734d62b0241513`). The executable baseline is unchanged at
  `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`, and the adoption establishes no new executable baseline.
- **Accepted independent review.** Assignment 17
  `Gate-B-D4-46-Assignment-17-Focused-Independent-Residual-Clause-Reverification-Report.md` (35,806 bytes, SHA-256
  `e2c8c69d16840b1a4baed88ed20cf3f12e7b63f3bf63b6a88e83d3b360cfffe8`), with the verdict **ACCEPT — READY FOR OWNER
  CONSIDERATION OF GOVERNING ADOPTION**. The owner accepted it. Its dispositions are GR-IR-01 to GR-IR-11 **CLOSED**
  (0 partially closed, 0 open, 0 not verified, no new material finding).
- **Superseded authority, in scope only (D4-47F governs; this is a pointer, not a restatement):**
  - **D4-46Z** and **D4-46AM** required authority to be valid at actual physical initiation. That requirement is
    superseded only within the exact scope of a validly admitted AD2 operation (D4-47C, D) and of an exact attended
    AD1, AD5 or AD6 step validly released under D4-47E. Within that scope, the deferred numerical windows of D4-46AM
    are replaced by the expected execution period stated in each record. Everywhere else, both apply unchanged.
  - **D4-46AK**: guest expiry re-evaluation is replaced on the qualified new AD2 path only. The epoch-commitment
    mechanism preference lapses with Revision 3.
  - **D4-46C**, **D4-45H** and **D4-46AF** are modified in release granularity only, by D4-47G. Independent
    design-boundary acceptance before implementation and the final composition review are retained.
  - Strategic directions change only as listed in §5 of
    `Gate-B-D4-46-Assignment-12-Governing-Authorization-Revision-Report.md` (Assignment 16 corrected copy; 39,436
    bytes, SHA-256 `fdf8ac8ad8de9657b34510e0c915251f494979f738a6267879b5fffe059aa632`). All other strategic directions
    are retained. No other decision is superseded, and there is no blanket repeal.
- **Surviving feasibility findings and duties.**
  - Retained under D4-47F:
    - **D4-46Z** and **D4-46AM**, retained parts: fail-closed owner state at the decision; conservative clock
      treatment; no new admission or release after expiry or effective withdrawal; prevention of an invalid new
      claim; resource and eligibility protection; the distinction between new effects and settlement; the
      non-approval of the original two-hour margin.
    - **D4-46AK**, retained parts: authenticated activation, attributable attachment, exact identity, replay refusal,
      launch interruption, terminal attempts and host attachment recovery.
    - **D4-46AL**, in full.
    - **D4-46AN**, expressly.
    - **D4-46AO** and **D4-46AP**.
  - Also retained:
    - **D4-46AA**, **AB**, **AC**, **AD**, **X** and **G**.
    - The principles of **D4-46Y**, **AE**, **AQ** and **AR**. Revision 3's mechanism selections do not apply to
      them, and the AQ envelope remains conditional planning only.
  - The following are historical and are not reopened:
    - The Assignment 8–11 conclusions, including Assignment 11's **NO CREDIBLE PATH ESTABLISHED**.
    - The Assignment 13 and 15 independent reviews and the Assignment 14 and 16 corrections.
    - Revision 7's acceptance (D4-46U).
  - Revision 3 remains an UNACCEPTED historical reference. Revision 4 is NOT COMMISSIONED.
- **Continuing implementation and empirical obligations.** The registers are unchanged:
  - Engineering: 43 CLOSED, 16 PARTIALLY CLOSED and 0 OPEN (59). D4-44-IR-01 remains CLOSED.
  - Design findings: SD-IR-01 to SD-IR-07 remain PARTIALLY CLOSED (5 BLOCKING, 2 MAJOR residual).
  - Empirical prerequisites: E-1 to E-19 remain NOT VERIFIED.
  - GAS-P4-007 remains a historical nonblocking partial finding. It gets targeted follow-up only if it recurs or new
    attributable evidence appears.
  - IO-1, IO-2, the ledger, the owner channel, persistence, anti-replay transport, guest capability, VMMS exclusion,
    restart reconciliation, resource enforcement, retention topology and empirical qualification remain assigned to
    the Development Resumption Plan increments. None is selected.
  - Adoption gives no implementation, empirical or closure credit.
- **Continuing operational and owner-release holds:**

  | Item | Status |
  |---|---|
  | Gate A | ACCEPTED |
  | Architecture C | RETAINED WITH SPECIFIED CONDITIONS |
  | D4-45 engineering | REVISIONS REQUIRED |
  | D4-45H design | Required, subject to the adopted D4-47 supersession and surviving obligations |
  | Gate B | UNACCEPTED |
  | Increment 1 bounded design | AWAITING SEPARATE OWNER AUTHORIZATION |
  | Persistent preparation | HOLD |
  | Corrective implementation | NOT AUTHORIZED |
  | Empirical verification | NOT AUTHORIZED |
  | Storage acquisition | NOT AUTHORIZED |
  | AU-9 | NOT AUTHORIZED |
  | Gate C | NOT AUTHORIZED |
  | WP2 | HOLD |
  | Implementation transfer | DEFERRED |
  | Additional expenditure | NOT AUTHORIZED |

---

## Administrative cross-reference (2026-12-21): D4-48 adopted on `phase-4`

**Administrative only (D4-46 Assignment 32).** This entry is not an owner decision, grants no authority,
and changes no entry above. The entries above remain accurate records of their historical state. The governing record
of D4-48 is the `phase-4` register, not this register.

- **Adopted governing authority.** The owner adopted **D4-48** (WP1 Gate B targeted governing reconciliation:
  attended release, bounded unattended execution and mechanism-neutral continuity on the revised AD2 route) on
  2026-12-21. It was prepared under D4-46 Assignment 30 (2026-12-20) and supplementally aligned before adoption. It
  was published by documentation-only adoption under Assignment 32.
- **Adopted governing commit.** `phase-4` `6965b8ec2c1219689f5441fa706265ae6f02094d` (parent
  `0c62130c23956580e04e30036a765219b2f94aed`). The changed governing documents are:
  - `docs/PHASE-4-DECISIONS.md` (blob `50832962e9f5a8c6e97a4f163c9e9effe577b847`);
  - `docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 9 (blob `6565466f6c83925f2c201791a8de71db5a44acf8`);
  - `docs/PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` Revision 3 (blob `4923c1eb89e79d35959e73b982ba14cd7ef50ee6`).

  The Architecture C boundary contract is unchanged at Draft 8 (blob `e3982b9798b602009282358e2b734d62b0241513`).
  The executable baseline is unchanged at `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`.
- **Accepted independent review.** Assignment 31
  `Gate-B-D4-46-Assignment-31-Focused-Independent-Governing-Reconciliation-Review-Report.md` (33,299 bytes, SHA-256
  `7b11ee8bd2fa25620bb9e19c4f9bea4a735a700cb8620e1b45d99116dc426f55`), with the verdict **ACCEPT — READY FOR OWNER
  GOVERNING ADOPTION CONSIDERATION**. The owner accepted it. It identified no material governing defect, no material
  owner-policy conflict and one nonblocking observation.
- **Superseded authority, in scope only (D4-48F governs; this is a pointer, not a restatement):**
  - On the revised ordinary AD2 route only, under the owner's explicit prospective policy disposition D4-48F(7),
    D4-47C's universal finite AD2 window and current owner pin are replaced. D4-46Z and D4-46AM are extended in scope
    accordingly. D4-46AN's "owner-pinned" authority becomes ordered release authority. D4-47C continues to govern the
    existing route.
  - The owner-approved B+2 continuity direction ceases to be the required mechanism. It is replaced by the
    mechanism-neutral requirements of supplement B.9.1. All nine B+2 conditions apply if B+2 is selected. The owner
    expressly superseded the mandatory preferred B+2 provider and per-transition mechanism direction of the
    Assignment 23 supplemental owner authorization within D4-48G's scope; that supersession is recorded in the D4-48
    adoption record on `phase-4`. No continuity mechanism is selected, configured, qualified or procured.
  - Strategic directions are superseded only to the precise extent of conflict with the three subjects of
    D4-48F(7), as recorded in D4-48F(8). There is no blanket repeal.
- **Retained:** D4-46AA, AB, AC, AD, AE, AL, AO, AP, AR, X, G; the principles of D4-46Y and AQ; D4-46AK as retained
  under D4-47F(2); every existing-route safeguard until qualified release (supplement B.0, B.12).
- **Registers unchanged:**
  - D1-IR-01 and D1-IR-05 PARTIALLY CLOSED — BLOCKING; B1, F1, F2 and L1 PARTIALLY CLOSED — BLOCKING; B2 CLOSED.
  - Engineering 43 / 16 / 0 (59). SD-IR-01 to SD-IR-07 PARTIALLY CLOSED. GR-IR-01 to GR-IR-11 historically CLOSED.
  - E-1 to E-19 NOT VERIFIED. E-20 proposed, unadopted, NOT VERIFIED.
- **Holds:** adoption releases nothing (D4-48L). Architectural development and routine correction remain suspended
  unless separately released. Persistent preparation and WP2 HOLD. AU-9, Gate C, empirical qualification,
  operational execution and additional expenditure NOT AUTHORIZED.

---

## Administrative cross-reference (2026-12-21): D4-49 adopted on `phase-4`

**Administrative only (D4-46 Assignment 38).** This entry is not an owner decision, grants no authority,
and changes no entry above. The entries above remain accurate records of their historical state. The governing record
of D4-49 is the `phase-4` register, not this register.

- **Adopted governing authority.** The owner adopted **D4-49** (WP1 Gate B supervised hosted verification and
  partial-acceptance path) on 2026-12-21. It was prepared under D4-46 Assignment 34, corrected under Assignment 36 and
  published by documentation-only adoption under Assignment 38.
- **Adopted governing commit.** `phase-4` `0b714dc69501f1fe014ce87c2e9f6ff6f647bd3a` (parent
  `6965b8ec2c1219689f5441fa706265ae6f02094d`). The changed documents are:
  - `docs/PHASE-4-DECISIONS.md` (blob `3f3617a31c993093560cba7b4e21d3df4addf374`);
  - `docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 10 (blob `5bdc09e90f233dad3d272bbfdd181dbbc619a48a`);
  - `docs/PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` Revision 4 (blob `988e338aeae45c0d635be42ada18409fc8a5b33d`);
  - `CLAUDE.md`, one administrative status clause (blob `76d04cf4ce4be0c8e9c8a5c2320a7ea7f49c0a88`).

  The Architecture C boundary contract is unchanged at Draft 8 (blob `e3982b9798b602009282358e2b734d62b0241513`).
  The executable baseline is unchanged at `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`.
- **Accepted independent review.** Assignment 37
  `Gate-B-D4-46-Assignment-37-Focused-Governing-Correction-Reverification-Report.md` (7,905 bytes, SHA-256
  `52c5843e61cc20dbe75b10d2cfc498e2bd0a6ae5ae7c8942d7ffe86e55ab3170`), with the verdict **ACCEPT — READY FOR OWNER
  GOVERNING ADOPTION CONSIDERATION**. The owner accepted it. The Assignment 35 verdict (CORRECTIONS REQUIRED) is
  retained as historical.
- **Controlling development plan (D4-49I; pointer only).** DRP Revision 2,
  `Gate-B-D4-46-Assignment-36-Corrected-Proposed-Development-Resumption-Plan-Revision-2.md` (13,463 bytes, SHA-256
  `e1f0e206e31fa9fcdfaa675e0715bdd1207fe0ed9149f2407448c96f71eaeb32`), replaces the Assignment 18 DRP and the
  Assignment 30 addendum, which are preserved as historical. No run-authorization mechanism is selected, and the
  hosted-readiness increment (Milestone 2) is not released for implementation.
- **Registers unchanged:**
  - D1-IR-01 and D1-IR-05 PARTIALLY CLOSED — BLOCKING; B1, F1, F2 and L1 PARTIALLY CLOSED — BLOCKING; B2 CLOSED.
  - Engineering 43 / 16 / 0 (59). SD-IR-01 to SD-IR-07 PARTIALLY CLOSED. GR-IR-01 to GR-IR-11 historically CLOSED.
  - E-1 to E-19 NOT VERIFIED. E-20 proposed, unadopted, NOT VERIFIED.
- **Holds:** adoption releases nothing (D4-49K). Assignment 29's findings and the cumulative nonconvergence stand;
  Alternative B is not adopted or resumed. Persistent preparation and WP2 HOLD. Gate B NOT ACCEPTED. AU-9 NOT
  AUTHORIZED until a run authorization under supplement Part C.3. Gate C, empirical qualification, operational
  execution and additional expenditure NOT AUTHORIZED.

---

## Administrative cross-reference (2026-12-23): D4-50 recorded on `phase-4`

**Administrative only (D4-46 Assignment 51).** This entry is not an owner decision, grants no authority, and changes
no entry above. The entries above, and `docs/PHASE-4-WP1-GATE-B-RESULTS.md`, remain accurate records of their
historical state. The governing record of D4-50 is the `phase-4` register, not this register.

- **Owner decision.** On 2026-12-23 the owner approved **D4-50** (WP1 partial Gate B acceptance and restricted Gate C
  transition), on the Assignment 50 consolidated independent formal results review
  (`Gate-B-D4-46-Assignment-50-Consolidated-Independent-Formal-Results-Review.md`, 17,896 bytes, SHA-256
  `8403202146310d0fb25dd024e0a9f20a409c49fe5961d671a07e990f47a36ce5`).
- **Recording commit.** `phase-4` `408646ccd1d5e5dcb3095f566a638f5c64e4a24c` (parent
  `0b714dc69501f1fe014ce87c2e9f6ff6f647bd3a`); `docs/PHASE-4-DECISIONS.md` blob
  `6207573583c7ecc7f3548718d804c1628ec2fad1` (169,624 bytes, SHA-256
  `baced611647960e10039762c0cc7e16debcfd82cc3b1a9baf48d46018525d0b8`). Acceptance and transition decision under the
  existing governing requirements; not a governing amendment.
- **Evidence on this branch accepted in part.** Only the cell-local observations of the D4-50 matrix, at E7
  `27222face66ba8d28406c6e076f1b55db163ea8e`, run `51378048704` attempt 1, evidence commit
  `c052bce8ecbedc108dd6553984ecc808bacc3cb7` (tree `93245acd972b722868e95f479359f9cda8452939`). Complete Gate B is not
  accepted. L16, Windows P1 and its dependent populations, W18 Proof 1 (g), complete V-H, P3, AU-7 and every Track P
  item remain unaccepted under their fail-closed routes.
- **Reuse (D4-50E).** No prototype, runner or assurance code on this branch is transferred to the product. This branch
  is not merged into `phase-4`. All formal evidence and both preservation copies are kept.
- **Holds:** D4-50H. Gate C is restricted to inventories, analysis and review planning; no implementation release.
  No formal Gate B execution, harness correction, persistent preparation, empirical qualification or expenditure.
  D-1 and D-3 conditional; D1 NOT ACCEPTED; E-1 to E-19 NOT VERIFIED; E-20 proposed, unadopted, NOT VERIFIED. WP2
  HOLD.

---

## Decision trail (preserved; superseded where the approved record differs)


*Original register (2026-11-15), as written for owner review:*

### D4-01 — Phase 4 gate and partial coverage
**Question.** Several People, Date and Place acceptance tests depend on later layers: P-003 needs dates of birth
and marriage, P-005 needs Claims, D-005 needs a round trip, EX-007 is Phase 8 and S-002/S-005/S-008 are Phase 7.
What exactly must pass for Phase 4?
- **A. Recommended.** The gate is the plan §9.1 matrix. Items marked Full must pass. Partial and Foundation items
  pass their Phase 4 part and are re-tested in the named phase.
- **B.** All P, D, L and C tests in full. That pulls Events, Claims and export forward and breaks the §62 phase
  order.

**Recommendation:** A.

### D4-02 — Friendly-ID prefixes
**Question.** Which objects get friendly IDs, and with which prefixes?

| Object | Proposal | Notes |
|---|---|---|
| Person | `P`, 5 digits | The spec example is `P00127`. |
| Place | `PL`, 5 digits | Alternative `L`, matching the L-tests. `PL` reads more clearly. |
| Mention | `M`, 5 digits | Optional. Useful in UI and history ("M00012 unresolved"). |
| Collective Reference | `CP`, 4 digits | Optional. |

**Alternatives.**
- **A. Recommended.** All four.
- **B.** Only Person and Place. Mentions and collective references are identified by Record and position, which
  is weaker for reference and for history.

**Compatibility.** Same checks as D3-07: 1–4 letters, unique, greedy parse. No collision with F, R, RP, S, CS or CT.
`PR` stays reserved for Property (spec `PR0041`). **Recommendation:** A.

### D4-03 — Person and Place lifecycle
**Question.** Lifecycle for Person, Place, Mention and Collective Reference.
- **A. Recommended.** ACTIVE or DELETED (recoverable), following D3-12. A deleted object stays reachable, marked
  deleted, and can only be restored. No purge. Persons may additionally be MERGED_INTO if D4-09 B is chosen.
- **B.** Also allow permanent purge. That is unnecessary and risks identity loss.

**Recommendation:** A.

### D4-04 ⚠ — Historical Date qualifiers and expression correction
**Question.** Which qualifiers exist, and can the source expression be corrected?

**Qualifiers proposed:**
- EXACT, ABOUT, ESTIMATED, CALCULATED, BEFORE, AFTER, BETWEEN, FROM_TO, UNKNOWN, NOT_INTERPRETED;
- plus an independent `uncertain` flag ("1847?").

**Alternatives.**
- **A.** Minimal set: EXACT, ABOUT, BEFORE, AFTER, BETWEEN, UNKNOWN. ESTIMATED and CALCULATED collapse into ABOUT,
  which loses a distinction genealogists use.
- **B. Recommended.** The full set above. BETWEEN (a range) and FROM_TO (a period) stay distinct.
- **Expression correction.** Correctable, with history: it fixes a typo in the transcription and the history keeps
  the original (A-004). Alternatively, immutable, with a correction meaning a new date. That is safer but harder
  for researchers.

**Recommendation:** B; the expression is correctable with history.

### D4-05 ⚠ — Historical Date storage and Phase 3 date fields
**Question.** How are dates stored, and do Phase 3 Record dates get an interpretation now?
- **A. Recommended.** A separate owned `historical_date` table, one row per dated field and never shared. Owners
  reference it by FK. `archival_record` gains `record_date_id` and `filing_date_id` beside the untouched text
  columns. The text stays authoritative; the interpretation is optional.
- **B.** Inline columns on every owner table. Simpler joins, but about 15 columns repeated on many tables, with
  validation duplicated.
- **C.** Defer Record date interpretation to Phase 5. That leaves D3-05's Phase 4 promise unmet.

Derived interval bounds (`earliest_day`, `latest_day`) are stored for Phase 7 search and are non-authoritative.
**Recommendation:** A.

### D4-06 ⚠ — Automatic date parsing
**Question.** May software turn "abt Mar 1847" into an interpretation?
- **A. Recommended.** A deterministic parser **proposes** an interpretation for common forms. Nothing is saved until
  the researcher confirms or edits it, and the row records `interpretation_origin`. An unparseable expression stays
  NOT_INTERPRETED, which is valid. **Existing Phase 3 date text is never parsed by migration or job** (UP-006).
- **B.** Parse automatically on save. Faster, but software normalisation becomes stored interpretation without a
  decision (A-006 risk).
- **C.** No parser. Every interpretation is entered by hand, which causes friction (UI-005).

**Recommendation:** A.

### D4-07 ⚠ — Birth, marriage and death dates before the Event model
**Question.** P-003 needs "married 1852" and "born 1849", but Events (birth, marriage) are Phase 6 (§21, §62).
- **A. Recommended.**
  - Phase 4 adds **no** vital-event fields.
  - SPOUSE relationships may carry optional start and end Historical Dates, which describe the relationship, not a
    Marriage Event.
  - P-003 is tested in Phase 4 as "no chronology validation exists between any dates or relationships", and fully
    in Phase 6 with Events.
- **B.** Interim "birth" and "death" summary dates on Person. Researchers get them sooner, but there would be two
  sources of truth once Events exist, and Phase 6 must reconcile them without reinterpretation (UP-006).
- **C.** Also defer relationship dates to Phase 6.

**Recommendation:** A.

### D4-08 ⚠ — What a Phase 4 relationship is
**Question.** Before Claims and Conclusions exist (Phase 5), what does a stored Person Relationship mean?
- **A. Recommended.**
  - A researcher-entered **interpretive** relationship (§9), with attribution, optional provenance (Record,
    Citation, note) and history.
  - Lifecycle ACTIVE or WITHDRAWN: withdrawal is kept, not deleted.
  - Competing relationships coexist (P-005).
  - Phase 5 attaches Evidence and Claims to these rows and never rewrites them.
- **B.** Store relationships only as Phase 5 Claims. Phase 4 would then have no relationships, which defeats the
  gate.
- **C.** Mark each relationship PROPOSED or ACCEPTED. That duplicates Candidate Resolution and Conclusion semantics
  early.

**Recommendation:** A.

### D4-09 ⚠ — Duplicate Persons (P-010)
**Question.** "Controlled merge **or** resolution preserves identity and history." Which does Phase 4 provide?
- **A. Recommended.**
  - Persons always coexist.
  - A **Person-identity candidate**: "P00127 may be P00133", with PROPOSED, RESOLVED, REJECTED or SUPERSEDED,
    using the same framework as Mentions.
  - No merge in Phase 4; RESOLVED records the decision only.
  - Physical merge, if wanted, comes later with its own design.
- **B.** Controlled merge now. P00133 becomes MERGED_INTO P00127; Names, relationships and Mentions are re-pointed
  with history; P00133's ID is retired and resolves to the survivor. P-010 is then complete, but this is the most
  complex and riskiest feature in the phase (identity, history, restriction, Phase 5 evidence attachment).
- **C.** Coexistence only, with P-010's "controlled merge or resolution" deferred.

**Recommendation:** A. It meets "resolution" with low risk and leaves merge to a separately designed later step.

### D4-10 — Person Name structure and provenance
**Question.** How detailed is a Name, and how is its provenance recorded?
- **A. Recommended.**
  - `name_as_written` is required and is the authority.
  - Optional parts: given, surname, prefix, suffix.
  - Type (D4-11) and optional valid-from/to dates.
  - Provenance: an optional Record, Citation or Mention reference plus a note.
  - Phase 5 adds Source Statement links.
- **B.** Structured parts only. That loses as-written forms, contrary to A-004.
- **C.** Free text only. Sorting and lookup by surname are weak.

**Recommendation:** A.

### D4-11 — Vocabularies and seeds
**Question.** Which vocabularies exist and what do they hold?

Following D3-08, seeds are only the values the specifications name. Administrators add, relabel and retire; codes
are never deleted or reused.

| Vocabulary | Seeds |
|---|---|
| Relationship types (§15; P-006, P-007, P-009) | PARENT_CHILD (parentage), SPOUSE, GUARDIAN_WARD, SIBLING, GRANDPARENT_GRANDCHILD (direct), MASTER_APPRENTICE, HOUSEHOLD_MEMBER |
| Parentage qualifiers (§15) | UNSPECIFIED, BIOLOGICAL, ADOPTIVE, STEP, FOSTER. **Fixed by the specification, not editable.** |
| Name types (P-001) | BIRTH, MARRIED, NICKNAME, VARIANT. Others are added by the Administrator. |
| Place types | None seeded, or COUNTY and STATE only, as L-002 names them. |

**Alternative.** Seed a broader genealogical set (ALIAS, RELIGIOUS, GODPARENT, TOWNSHIP, …). Convenient, but beyond
the specification.

**Recommendation:** spec-named seeds only.

### D4-12 ⚠ — Mentions: anchor and Record Role linkage (D3-01)
**Question.** Where is a Mention anchored, and how does a Role refer to a Person?

**Anchor.** A Mention belongs to an Archival Record (required in Phase 4). Optional Citation and File page
anchors come later.

**Role linkage.**
- **A.** Role → Person directly (a nullable `person_id` on `record_role`). Simplest, but it bypasses
  Proposed/Resolved: a link is an unrecorded resolution (C-003, C-004).
- **B. Recommended.**
  - A Mention may be **Role-backed**: `mention.record_role_id`, with its wording read from the Role's
    `party_as_written`, so the text is never duplicated.
  - Identity flows only through Candidate Resolution.
  - "Link this grantor to P00127" creates or uses the Role's Mention and records an explicit RESOLVED decision in
    one deliberate action.
  - Free Mentions (C-001) carry their own `wording_as_written`.
  - The accepted `record_role` table is unchanged.
- **C.** A Mention always copies the wording at creation. There would be two copies of the as-written text, which
  can diverge.

**Also.** Existing Roles get no Mentions by migration. A Mention is created on first use (UP-006).
**Recommendation:** B.

### D4-13 ⚠ — Candidate Resolution: targets and the one-RESOLVED rule
**Question.** How are candidates stored, and how many can be RESOLVED?

**Target typing.**
- **A. Recommended.** Typed nullable FKs (`candidate_person_id`, `candidate_place_id`, later others) with CHECK
  exactly one, matching the Mention kind. Referential integrity is kept, and §60 bans a generic target.
- **B.** Polymorphic `(target_type, target_id)`. More extensible, but no FK integrity and EAV-like.

**Cardinality.**
- At most one RESOLVED per Mention (partial unique index).
- A resolution change supersedes the previous one (kept, linked with `superseded_by`).
- A Mention naming several people is a collective reference (D4-14), not multiple resolutions.

**Phase 5 overlap.** §62 places "Candidate Resolution history" in Phase 5. Phase 4 keeps the full state trail as
rows and Change History; Phase 5 links Evidence to it.

**Recommendation:** A with these rules.

### D4-14 — Collective Person Reference (P-008)
**Question.** How is a group of people preserved without manufacturing individuals?
- **A. Recommended.**
  - A collective reference on a Record: wording as written, an optional anchor (a Person or Mention: "my deceased
    son John"), an optional count when the source states one, and a note.
  - Members are added only explicitly by the researcher, each with its own Candidate Resolution state.
  - No implied relationships between members, or between members and the anchor, unless entered.
- **B.** Wording only, with members deferred to a later phase. Simpler, but later identification has nowhere to go.

**Recommendation:** A.

### D4-15 — Permissions
**Question.** Which permission governs editing the new objects?
- **A. Recommended.** Reuse EDIT_RECORDS (Editor) for people, places, mentions and resolutions, and
  MANAGE_VOCABULARIES (Administrator) for vocabularies. Add VIEW_RESTRICTED_PEOPLE (Administrator) if D4-16 is
  approved.
- **B.** A new EDIT_PEOPLE_PLACES permission. Finer control, but no role in the specification needs the
  distinction.

**Recommendation:** A.

### D4-16 ⚠ — Restriction of Persons (and Places)
**Question.** Can a Person, and therefore its private details, be restricted?

Living-person privacy is a real genealogical need. SEC-004 and §43 require object-level Restricted, and full policy
and propagation are Phase 9 (P2-H, D3-04).
- **A. Recommended.**
  - Person has NORMAL or RESTRICTED, Administrator-only, with no propagation.
  - Its Names, relationships, collective memberships and resolutions are hidden whenever any Person they name is
    hidden.
  - Hidden and nonexistent IDs give identical answers on every path.
  - Places carry no restriction in Phase 4 (as Sources in D3-04, choice 7).
- **B.** No Person restriction until Phase 9. Simpler, but no way to protect living people until then.
- **C.** Restrict Names and relationships individually. Fine-grained, and much more leak surface.

**Recommendation:** A.

### D4-17 — Living status (SEC-006)
**Question.** How is living status recorded?
- **A. Recommended.** An explicit `living_status` of UNKNOWN (default), LIVING or DECEASED, set only by a person.
  Nothing is ever derived from a missing death date. Phase 9 may use it for privacy policy.
- **B.** No field. SEC-006 is satisfied trivially, but a researcher cannot record a known status.

**Recommendation:** A.

### D4-18 ⚠ — Jurisdiction model (L-002, O-005)
**Question.** Is a jurisdiction a Place or a separate entity? §11 says "Jurisdiction relationship/history" and §13
says "Separate physical Place, Place Name, and Jurisdiction".
- **A. Recommended.**
  - A jurisdictional unit (county, state, parish) is a **Place** with a type.
  - Jurisdiction is a **time-bounded relationship**, `jurisdiction_link` (Place within jurisdiction Place, kind,
    valid-from/to, provenance).
  - Place, Place Name and Jurisdiction stay separate concepts.
  - A county's government is an Organization (Phase 6) and its courthouse a Structure (Phase 6), both distinct
    (O-005).
- **B.** A separate Jurisdiction entity with its own names and hierarchy, plus Place-in-Jurisdiction links. Spatial
  and administrative identities are kept fully apart, at the cost of a fourth model and duplicated naming and
  history machinery.

**Recommendation:** A.

### D4-19 — Source `jurisdiction_text` (D3-06)
**Question.** Should Phase 4 link a Source to a jurisdiction Place?
- **A. Recommended.** Not in Phase 4. The text stays as written; the link comes with Organization (Phase 6), so
  creator and jurisdiction are linked together.
- **B.** Add an optional `jurisdiction_place_id` now, beside the text.

**Recommendation:** A, which keeps the scope tight.

### D4-20 — Place location
**Question.** How is a Place's location recorded?
- **A. Recommended.** `approximate_location` text plus optional decimal latitude and longitude with a
  free-text precision note. No GIS, no maps, no spatial index (§60).
- **B.** Text only.

**Recommendation:** A.

### D4-21 — Finding candidates in Phase 4
**Question.** How does a researcher find candidate Persons?

C-002 needs a way to find "three plausible Robert Andrews" to propose; global and fuzzy search are Phase 7.
- **A. Recommended.** A plain case-insensitive *contains* lookup over every documented Name (and Place Name),
  ordered alphabetically, with no scoring, ranking or suggestion. Results are for selection only.
- **B.** Lookup by `P` ID only.

**Recommendation:** A.

### D4-22 — Sex or gender on Person
**Question.** The specifications never mention it. Should Phase 4 add it?
- **A. Recommended.** Not in Phase 4. It is not specified; it can be considered later with its own semantics
  (as recorded vs. as concluded).
- **B.** An optional "sex as recorded" field.

**Recommendation:** A. **This is an owner call:** genealogists commonly expect it.

### D4-23 — Sibling and half-sibling
**Question.** SIBLING is a seeded type. Does Phase 4 qualify it as full, half or step?
- **A. Recommended.** SIBLING carries no qualifier in Phase 4. A sibling link is only what a source states directly.
  Shared parents never create one (A-009). A qualifier vocabulary can be added later.
- **B.** Reuse the parentage qualifiers for siblings. That conflates two different meanings.

**Recommendation:** A.

### D4-24 ⚠ — Creating a Person or Place from a Mention
**Question.** May a researcher create a new Person or Place directly from a Mention?

C-001 and BI-006 forbid creating a Person merely to save, or silently.
- **A. Recommended.** "Create new Person/Place from this Mention" is a separate, explicit action. It records the new
  object, an initial Name taken from the wording (the wording itself stays on the Mention or Role), and an explicit
  RESOLVED decision attributed to the researcher. It is never a default or automatic step.
- **B.** No shortcut. The researcher creates the Person first, then resolves the Mention. More friction (UI-005).

**Recommendation:** A.

---

## Revisions from the architectural clarification (PROPOSED, 2026-11-15)

**Trail only; superseded by the approved record above.** At the time of writing: not approved. These revise the recommendations above; the original options stay recorded for comparison. Full
analysis, examples and alternatives: [`PHASE-4-ARCHITECTURAL-CLARIFICATIONS.md`](PHASE-4-ARCHITECTURAL-CLARIFICATIONS.md).

| Decision | Revised recommendation (PROPOSED) | Clarification § |
|---|---|---|
| D4-04 ⚠ | `form` (POINT, BEFORE, AFTER, BETWEEN, FROM_TO, FROM, TO, UNKNOWN, NOT_INTERPRETED) plus per-point `modifier` (EXACT, ABOUT, ESTIMATED, CALCULATED), per-point `uncertain`, `dual_year`, `calendar` and new `year_start`. `interpreted_expression` exposes stale interpretations after an expression correction. | §2.1–2.2 |
| D4-05 ⚠ | Search envelope stored as Julian Day Numbers (`earliest_jdn`, `latest_jdn`, NULL = open), derived and non-authoritative. Conservative widening for partial dates, unspecified calendar and unspecified Julian year start; approximation never widened in storage. | §2.3–2.4 |
| D4-06 ⚠ | Deterministic English grammar; refuses ambiguous numeric dates, regnal years and seasons. Proposals saved only on explicit confirmation, which records origin, actor, time and `interpreted_expression`. No background, import or migration parsing. | §2.5 |
| D4-07 ⚠ | Unchanged (A). Relationship periods labelled "period as entered", never synchronised with Phase 6 Events. Test status split Complete / Partial with the completing phase named. | §6 |
| D4-09 ⚠ | Person-identity proposals: PROPOSED, RESOLVED, REJECTED (no SUPERSEDED). RESOLVED changes no data; no merge; no stored or inferred transitivity; contradictions flagged, never blocked. | §3.5 |
| D4-13 ⚠ | Fixed state meanings and transitions (P→R, P→X, R→X, R→S only as part of Resolve), trigger-enforced; attribution set once; resolving does not close other proposals; deleted candidates shown, not cleared. | §3.2–3.4 |
| D4-14 | `collective_reference` (Role-backed or wording-backed, anchor Mention, `stated_count` with `count_as_written`), `collective_named_mention`, `collective_member` (PROPOSED/RESOLVED/REJECTED, several RESOLVED). Count is not a limit. Membership creates nothing else. | §4 |
| D4-15 | Unchanged; adds VIEW_RESTRICTED_PEOPLE (Administrator only), required by D4-16. | §5 |
| D4-16 ⚠ | Policy S (complete suppression). Restriction on Person, Mention, Collective Reference and identity proposal; invariant that NORMAL objects never target a RESTRICTED Person; restricting a linked Person is a previewed, explicit, single-transaction action; lifting never cascades; several Mentions per Role. | §5.2–5.4 |
| D4-18 ⚠ | Model A refined: `place_type` category (LOCALITY, JURISDICTIONAL, OTHER); `jurisdiction_link.jurisdiction_kind` and `basis` (RECOGNISED, CLAIMED, DISPUTED, UNKNOWN); optional `place_derivation_link` (owner may defer); documented reading of "physical Place" for jurisdictional units. | §1 |
| **D4-25 ⚠ (new)** | Calendar UNSPECIFIED is never assumed Gregorian or Julian; the envelope covers both readings. | §7 C-4 |
| **D4-26 ⚠ (new)** | "YYYY-YYYY" is proposed as BETWEEN; FROM_TO offered at confirmation; never decided silently. | §7 C-5 |
| **D4-27 ⚠ (new)** | Sanction the explicit, previewed restriction of linked Mentions, collectives and identity proposals when a Person is restricted, as distinct from D3-04's prohibited automatic propagation. | §7 C-1, C-2 |

### Revision 2: final architectural corrections (PROPOSED, 2026-11-15)

**Trail only; superseded by the approved record above** (D4-28 was approved as modified, not as written here). At the time of writing: not approved. These supersede the matching rows of the table above. See clarifications §2.2–§2.6, §5.5 and §10.

| Decision | Revised recommendation (PROPOSED) |
|---|---|
| D4-04 ⚠ | Adds: a dual year implies a MARCH_25 year start, and an explicit JANUARY_1 with a dual year is refused; any calendar may carry a dual year or MARCH_25; explicit GREGORIAN before 15 Oct 1582 is proleptic and noted; unsupported year-start styles are never mapped. |
| D4-05 ⚠ | The stored bounds are the **calendar-unit envelope**: the convex hull of every reading left open by precision, calendar and year start. Julian/Gregorian differences are computed per date by the two calendar algorithms, never as a constant; the earlier "at most 13 days" is withdrawn. ABOUT, ESTIMATED, CALCULATED and "?" never move the bounds. Phase 7 applies a versioned, query-time tolerance per modifier, labels approximate matches and never writes back. |
| D4-16 ⚠ | The invariant also covers collective anchors and named Mentions, and is enforced by deferred commit-time constraint triggers. |
| D4-25 ⚠ | An UNSPECIFIED calendar keeps both readings and is not narrowed by era. |
| **D4-27 ⚠** | The restriction protocol of clarifications §5.5: persisted preview with item `row_version`s; one-transaction confirmation; recompute and compare, where any difference means STALE and nothing is applied; global lock order (Person before Mention before collective before identity proposal, UUID order within each); deferred integrity triggers; idempotent, retryable confirmation; large operations run as one job transaction; an absolute ceiling; never chunked. |
| **D4-28 ⚠ (new)** | `MARCH_25_LAST_YEAR`, proposed 1750, bounds year-start widening for an UNSPECIFIED year start. This is a regional fact; the owner chooses the value. |
| **D4-29 (new)** | Re-proposing a rejected candidate creates a new attributed row and requires a rationale. The earlier rejection is shown and never blocks. |

### Revision 3: supplement (PROPOSED, 2026-11-15)

**Trail only; superseded by the approved record above** (D4-30 approved as B, Phase 6). At the time of writing: not approved. See clarifications §1.5 and §10.6.

| Decision | Recommendation (PROPOSED) |
|---|---|
| D4-18 ⚠ | As in Revision 1, with formation links removed from Phase 4 (see D4-30) |
| **D4-30 ⚠ (new): county-formation relationships** | **Options:** **A**, include a minimal dated, sourced `place_derivation_link` (WHOLLY, PARTLY or UNKNOWN) in Phase 4; **B**, defer it and keep jurisdiction change as dated containment links plus sourced notes. **Recommendation: B.** No specification requires it in Phase 4; containment meets L-002 accurately; and modelling formation alone, before Evidence and Events exist, risks a competing second representation of boundary changes later. **Cost of B:** the parent-county question for areas without locality Places is answered only by notes until the later phase. **Owner question:** which phase receives formation and boundary-change relationships (Phase 6 is the natural candidate). |
