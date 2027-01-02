# Phase 4 owner-decision register (People, Dates and Places)

> **D4-49 ADOPTED (owner, 2026-12-21; documentation-only adoption under D4-46 Assignment 38).** This revision was
> prepared under D4-46 Assignment 34 (2026-12-21), corrected under Assignment 36 (2026-12-21) for the findings of the
> Assignment 35 focused independent governing review, and accepted by the Assignment 37 focused correction
> reverification. It appends the decision D4-49. Base: `phase-4` `6965b8ec2c1219689f5441fa706265ae6f02094d`, blob
> `50832962e9f5a8c6e97a4f163c9e9effe577b847` (144,888 bytes, SHA-256
> `90c475fc4bc346d22ae434a0bfe60522eed73ed4941e4de04471eb515f873240`). Relative to that base, the only changes are this
> notice, the D4-49 status line in the header and the D4-49 section after D4-48. D4-48 and every earlier decision,
> notice and trail entry are unchanged.
>
> **D4-48 ADOPTED (owner, 2026-12-21; documentation-only adoption under D4-46 Assignment 32).** This revision was
> prepared under D4-46 Assignment 30 (2026-12-20), supplementally aligned before adoption under the owner's Assignment
> 30 supplemental commission (2026-12-20) and independently accepted by Assignment 31. It appends the decision D4-48.
> Base: `phase-4` `0c62130c23956580e04e30036a765219b2f94aed`, blob
> `25233c2c76f6a8c04aeb58c76c34d057a78234a0` (112,090 bytes, SHA-256
> `5eed49fec15441bbfd1c8d8a3190130a98910414a509abd3fd95a3b92ca912e4`). Relative to that base, the only changes are this
> notice, the D4-48 status line in the header and the D4-48 section after D4-47. D4-47 and every earlier decision,
> notice and trail entry are unchanged.
>
> **D4-47 ADOPTED (owner, 2026-12-18; documentation-only adoption under D4-46 Assignment 18).** This revision was
> prepared under D4-46 Assignment 12 (2026-12-17) and corrected under D4-46 Assignments 14 and 16 (2026-12-18). Base:
> `phase-4` `b2cbd5836e9a761e9a971c76abb035cea06a5740`, blob `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` (89,354 bytes,
> SHA-256 `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909`). Relative to that base, the only changes
> are this notice, the D4-47 status line in the header and the D4-47 section before the decision trail. Every other
> line is the base text.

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
**D4-38** (2026-12-01: preparation continuation and non-evidentiary hosted shakedowns), **D4-39** (2026-12-04:
consolidated corrective work) and **D4-40** (2026-12-07: consolidated final preparation, with the conditional
feasibility-branch approvals D-1…D-9) were approved by the owner and recorded on branch
`phase-4-gate-b-feasibility`; they are transcribed below administratively under D4-41G (2026-12-09). None of
them accepts Gate B, authorizes AU-9 or transfers feasibility implementation.
**D4-47** (WP1 Gate B preparation, evidence-recording and attended-step authorization policy) was **ADOPTED** by
the owner on 2026-12-18 (D4-46 Assignment 12, 2026-12-17; corrected under Assignments 14 and 16, 2026-12-18;
independently accepted by Assignment 17; adopted under Assignment 18); see its section below. The owner approved
policy decisions OD-12-1 to OD-12-4 on 2026-12-18. Adoption releases no implementation, empirical verification,
persistent preparation, AU-9, Gate B acceptance, Gate C or WP2 work (D4-47I).
**D4-48** (WP1 Gate B targeted governing reconciliation: attended release, bounded unattended execution and
mechanism-neutral continuity on the revised AD2 route) was **ADOPTED** by the owner on 2026-12-21 (D4-46 Assignment
30, 2026-12-20; supplementally aligned under the owner's Assignment 30 supplemental commission, 2026-12-20;
independently accepted by Assignment 31; adopted under Assignment 32); see its section below. Adoption releases no
implementation, empirical verification, persistent preparation, AU-9, Gate B acceptance, Gate C or WP2 work (D4-48L).
**D4-49** (WP1 Gate B supervised hosted verification and partial-acceptance path) was **ADOPTED** by the owner on
2026-12-21 (D4-46 Assignment 34, corrected under Assignment 36; independently reviewed by Assignments 35 and 37; adopted under
Assignment 38); see its section
below. Adoption releases no design, implementation, AU-9 execution, Gate B acceptance, Gate C or WP2 work (D4-49K).
**D4-50** (WP1 partial Gate B acceptance and restricted Gate C transition) was **APPROVED** by the owner on
2026-12-23 (D4-46 Assignment 51, on the Assignment 50 independent results review); see its section below. Gate B is
accepted in part only; Gate C may begin within the D4-50H boundary; no implementation release is granted (D4-50H).
**Gate C increment C1** was **ACCEPTED** by the owner on 2026-12-23 (D4-46 Assignment 54, on the Assignment 53
independent implementation review), components A–D only, at `023bf55`; see its entry below. The same assignment
released bounded increment C2 (B-9). C2, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increment C2** was **ACCEPTED** by the owner on 2026-12-25 (D4-46 Assignment 58, on the Assignment 55
review and the Assignment 57 focused reverification), at the corrected executable `11d516c`; finding 55-01 is closed.
The same assignment records **OD-1 adopted: D-LP-9 (a)** administrator coordination for GAS-P4-003, and releases
bounded increment **C3** implementing it; see the entry below. C3, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increment C3** was **ACCEPTED** by the owner on 2026-12-25 (D4-46 Assignment 60, on the Assignment 59
independent implementation review), at `edca50f`, with a specific owner-approved evidence substitution; finding 59-01
and issue GAS-P4-003 are closed. See the entry below. WP1 and Gate C remain NOT ACCEPTED, and no further increment is
released.
**D4-51** (WP1 Gate C development and activation boundary) was **ADOPTED** by the owner on 2026-12-25 (D4-46
Assignment 61), exactly as drafted in the Assignment 60 record section 4; see its section below. The same assignment
releases bounded increment **C4** (durable operation-ownership core), development-only. D4-51 itself releases no
increment and no activation (D4-51F). C4, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increments C4 and C5** were **ACCEPTED** by the owner within their isolated development scopes: C4 at `9c05a15` on
2026-12-25 (D4-46 Assignment 65), C5 at `3ec19ab` on 2026-12-26 (D4-46 Assignment 73, on the Assignment 72 confirmation).
Assignment 73 also releases bounded increment **C6** (records-domain lock ordering, GAS-P4-002) and records **OD-2 adopted:
D-LP-3** for File correction. See the entries below. C6, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increment C6** was **ACCEPTED** by the owner on 2026-12-26 (D4-46 Assignment 75, on the Assignment 74 independent
implementation review), at `9a07c5c`; GAS-P4-002 is closed within the released records-domain scope. The same assignment
releases bounded increment **C7** (transaction and connection integrity, GAS-P4-038 and GAS-P4-039). See the entry below.
C7, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increment C7** was **ACCEPTED** by the owner on 2026-12-26 (D4-46 Assignment 77, on the Assignment 76 independent
implementation review), at `33f541a`; GAS-P4-038 and GAS-P4-039 are closed. The same assignment records **D-2 adopted for
the product migrator** and releases bounded increment **C8** (migration integrity, GAS-P4-037 and GAS-P4-040). See the
entry below. C8, WP1 and Gate C remain NOT ACCEPTED.
**Gate C increment C8** was **ACCEPTED** by the owner on 2026-12-26 (D4-46 Assignment 79, on the Assignment 78 independent
implementation review), at `c4dfc65`; GAS-P4-037 and GAS-P4-040 are closed. The same assignment releases bounded increment
**C9** (ingest and repair windows over durable ownership, isolated development only). See the entry below.
**Gate C increment C9** was **ACCEPTED** by the owner on 2026-12-27 (D4-46 Assignment 83, on the Assignment 82 independent
confirmation), at `4f0a62b`, within its isolated development scope; findings 80-01 and 80-02 are closed. The same assignment
releases bounded increment **C10** (ordinary-product durability, GAS-P4-041 and GAS-P4-043). See the entry below.
**Gate C increment C10** was **ACCEPTED** by the owner on 2026-12-27 (D4-46 Assignment 85, on the Assignment 84 independent
implementation review), at `4daf3d5`, within its ordinary-product durability scope; GAS-P4-041 and GAS-P4-043 are closed and
GAS-P4-044 is raised to MAJOR. The same assignment records **OD-2 for administrative retry and closure** and the outcome of a
**superseded repair** (GAS-P4-042), and releases bounded increment **C11** (the remaining Group 3 preservation windows,
isolated development only). See the entry below. C11, WP1 and Gate C remain NOT ACCEPTED.
**D4-52** (WP1 development acceptance and WP2 release) was **ADOPTED** by the owner on 2026-12-31 (D4-46 Assignment 110, on the
Assignment 109 independent closing review). Gate C is accepted in part, WP1 within its development scope, and WP2 (People) is
released for development. The entries for C12 to C14 and the WP1 closing increment are below, by assignment.
**WP2 (People)** was **ACCEPTED within its development scope** by the owner on 2027-01-01 (D4-46 Assignment 114, on the Assignment 113 independent
confirmation), at `eeac1ba`; findings 111-01 and 111-02 are closed. The same assignment releases **WP3 (Places)** for development. See the entry below.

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

## Administrative transcription (D4-41G, 2026-12-09): D4-38, D4-39 and D4-40

**Administrative only.** The three entries that follow are copied **verbatim** from `docs/PHASE-4-DECISIONS.md` on branch `phase-4-gate-b-feasibility` at commit `a9870d1e1b9938ff6cdc507162ad81074fb2ae22`, under the owner's D4-41G authorization (2026-12-09; recorded on that branch): "an administrative-only phase-4 change to reconcile D4-38 through D4-40 and corresponding status text, naming exact refs and preserving all holds. No feasibility implementation transfer." No wording is changed; statements inside them such as "recorded on branch `phase-4-gate-b-feasibility` only" and "`phase-4` is not modified" describe the situation when each was approved. Section SHA-256 (UTF-8, from its heading to the next entry's heading): D4-38 `ba122cd4f4b65a757b21ffd7274614dd6e504dfa41f60abd64c468d16d6763f9`; D4-39 `8165a555327af381180d0dba72f2ce2bd5445ef2714a2b4b0042a5d2b1f28881`; D4-40 `0044046b948aa23a1856b998907293131390aaea9a07bb23d6704b67cbcdd83f`. Target base: `phase-4` at `776af970c506a22314938f1a5397341709d1574f`. Nothing else is transcribed: no implementation, migration, test, harness code, workflow, substantive contract or plan amendment, and not the proposed governing amendments (they remain PROPOSED). D4-41 itself stays on the feasibility branch. Relative links inside the copied entries name documents that exist on the feasibility branch at the source commit.

**Holds (unchanged):** AU-9 NOT AUTHORIZED; Gate B UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD; persistent VM provisioning and execution NOT AUTHORIZED; implementation transfers NOT AUTHORIZED.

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

## Administrative entry (D4-46D–E and D4-46I–S, 2026-12-13 to 2026-12-14): Revision 5 governing incorporation

**Administrative only.** The owner approved D4-46D (the complete independent Revision 5 governing incorporation
proposal: placement, exact wording, consequential consistency edits, the canonical field name
`effect_owner_process_id` and attribution-only `effect_owner_started_at`) and D4-46E (documentation-only
incorporation on this baseline). D4-46A–H are recorded in full on branch `phase-4-gate-b-feasibility`.
- **Baseline:** `phase-4` `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`.
- **Approved payload:** Revision 5, `docs/PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md` at
  `86b77f91cc8b471fe7d26560073a40b81357e0db` (43,197 bytes, SHA-256
  `024fcafc5fefe0dce65184e382f55a41206466a4e38702a9fc94be77524591a6`).
- **Placement and wording instruction:** the independent incorporation proposal, preserved on the feasibility branch
  as `docs/PHASE-4-WP1-GATE-B-D4-45-REVISION-5-GOVERNING-INCORPORATION-PROPOSAL.md` (31,987 bytes, SHA-256
  `0612a1471fe91eb0979a87ab1e8265a397e77e6a059784d884268af57ef952b9`).
- **Documents changed:** [`PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md),
  [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md), and the new supplement
  [`PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md).
- **Not incorporated:** A (already executed at this baseline); B-7 (deferred). D-8 remains outstanding.
- **Consistency, revision and placement decisions (owner-approved):**
  - D4-46I: the token placeholder in T-1, T-4 and T-6 is `<token fields>`, the complete token field population of §5.4.
  - D4-46J: contract §12 Proof 2 (f) identity wording replaced with the approved text; Proof 2 (q) inspected.
  - D4-46K: the contract advances to **Draft 8** and the plan to **Revision 7**. Draft 7 (`5cfb0b4`) remains the
    historical Gate A baseline (D4-33); Plan Revision 6 (`709da2c`) remains the D4-36 baseline.
  - D4-46L: plan §5.6 Proof 1 cases (a) and (k) AU-6 cross-reference placed after the case table (owner-approved).
  - D4-46M: one-time documentation-only publication with a `[skip ci]` commit marker; no general CI policy.
  - D4-46N: contract §9.1 inventory count corrected to "**New columns:** six.", agreeing with the six §5.4 token
    fields; documentation only, no new field, schema, migration or implementation.
- **Independent review and bounded correction (owner-approved, 2026-12-14):**
  - D4-46O: the independent Assignment 2 governing incorporation review (REVISIONS REQUIRED) is accepted;
    governing acceptance of the Draft 8 / Revision 7 incorporation is withheld pending correction and verification.
  - D4-46P: contract §5.4 adds the independent DOC-01 closure paragraph, and the T-1, T-4 and T-6 (row lock and
    update) comparison predicates compare the complete six-field token. T-3 is unchanged.
  - D4-46Q: DOC-02 (contract header and §15 cite D4-46N) and DOC-03 (plan §2 historical planning baseline label)
    corrected; DOC-04 and DOC-05 accepted as observations with no change.
  - D4-46R: documentation-only publication with a one-time `[skip ci]` marker; no general CI policy.
  - D4-46S: focused independent re-verification of these corrections is required before owner acceptance.

This entry authorizes no schema change, migration, implementation, transfer or execution. Independent documentation
verification and owner acceptance remain required.

**Holds (unchanged):** Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED CONDITIONS; AU-9 NOT AUTHORIZED; Gate B
UNACCEPTED; Gate C NOT AUTHORIZED; WP2 HOLD; implementation transfer DEFERRED; persistent operations NOT AUTHORIZED.

---

## Adopted decision (owner, 2026-12-18): D4-47 WP1 Gate B preparation, evidence-recording and attended-step authorization policy

**Status: ADOPTED (owner, 2026-12-18; documentation-only adoption under D4-46 Assignment 18).** Prepared by the builder (Claude Code) under D4-46 Assignment 12 (2026-12-17) and
corrected under D4-46 Assignment 14 (2026-12-18) to resolve the Assignment 13 findings GR-IR-01 to GR-IR-11, then
under D4-46 Assignment 16 (2026-12-18) only for GR-IR-02 and GR-IR-04, which the Assignment 15 reverification found
PARTIALLY CLOSED (the other nine were found CLOSED). On
2026-12-18 the owner approved the four policy decisions OD-12-1 to OD-12-4, each with the exact modification
specified in Assignment 13 §7; this entry implements them. That approval is a policy decision. It is not adoption of
this entry or of the revised governing documents, which requires focused independent reverification, owner approval
of the corrected revision and a separately authorized documentation-only adoption. This entry had no effect until
then; those conditions were met on 2026-12-18 (adoption record below). Supporting records: `Gate-B-D4-46-Assignment-12-Governing-Authorization-Revision-Report.md` (Assignment 16
corrected copy), `Gate-B-D4-46-Development-Resumption-Plan.md` (Assignment 16 corrected copy),
`Gate-B-D4-46-Assignment-14-Targeted-Governing-Revision-Correction-Report.md` and
`Gate-B-D4-46-Assignment-16-Final-Targeted-Governing-Clause-Correction-Report.md`.

**Adoption record (administrative, D4-46 Assignment 18, 2026-12-18).**
- **Independent review.** Assignment 17 report
  `Gate-B-D4-46-Assignment-17-Focused-Independent-Residual-Clause-Reverification-Report.md` (35,806 bytes, SHA-256
  `e2c8c69d16840b1a4baed88ed20cf3f12e7b63f3bf63b6a88e83d3b360cfffe8`): **ACCEPT — READY FOR OWNER CONSIDERATION OF
  GOVERNING ADOPTION**. The owner accepted Assignment 17 and its verdict.
- **Governing findings (Assignment 17 independent dispositions, accepted by the owner).** GR-IR-01 to GR-IR-07
  (original severity BLOCKING), GR-IR-08 to GR-IR-10 (MAJOR) and GR-IR-11 (MINOR): all **CLOSED**. Totals: 11 CLOSED,
  0 PARTIALLY CLOSED, 0 OPEN, 0 NOT VERIFIED; no new material governing finding. These dispositions are Assignment
  17's, not this adoption's.
- **Approved revision.** The owner approved the exact Assignment 16 package (aggregate 368,608 bytes) for adoption:
  - `PHASE-4-DECISIONS.md` draft: 108,700 bytes, SHA-256
    `fc56a27bd23ea3ac35cc5ea6bfa4b0252ce41af4ba1b3c301ada587a209cf5ad`;
  - `PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md` draft: 61,329 bytes, SHA-256
    `edfb2422f8ed7ecefbb5b6b9f3f024540bbb4dafa2dbde44b56167cfe51b7d1a`;
  - `PHASE-4-WP1-GATE-B-PLAN.md` draft: 76,384 bytes, SHA-256
    `ddb9230fb1100c22eda8e78913a4370c3408f21adbdf105e9b4d85a8a575b7ad`;
  - `Gate-B-D4-46-Assignment-12-Governing-Authorization-Revision-Report.md` (Assignment 16 corrected copy; its §5 is
    the strategic-direction supersession list referred to in D4-47F): 39,436 bytes, SHA-256
    `fdf8ac8ad8de9657b34510e0c915251f494979f738a6267879b5fffe059aa632`;
  - `Gate-B-D4-46-Development-Resumption-Plan.md` (Assignment 16 corrected copy): 42,140 bytes, SHA-256
    `9d66111f90e76486e0408fa30333af151c48ef178d743629c28fc391e8c9572a`;
  - `Gate-B-D4-46-Assignment-16-Final-Targeted-Governing-Clause-Correction-Report.md`: 40,619 bytes, SHA-256
    `61dd685bb73e8a1de9cea826472ca9c5e4951e417063f8a421b5e9a45a61a596`.
- **Adopted text.** This register, [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) Revision 8 and
  [`PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) Revision 2 are the
  three approved drafts with administrative adoption changes only (status labels, this record and adoption
  cross-references). No normative requirement is changed, and the OD-12-1 to OD-12-4 quotations in D4-47C, D, E and G
  are unchanged. The Architecture C boundary contract stays at Draft 8, unchanged. The executable baseline stays
  `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`; documentation adoption establishes no new executable baseline.
- **Adopted commit.** The `phase-4` commit that publishes this adoption is identified in the D4-47 cross-reference
  entry of the feasibility register (`phase-4-gate-b-feasibility`), which also records the scoped supersession and the
  surviving feasibility duties.
- **Effect.** Adoption changes only D4-47's governing status. It releases nothing (D4-47I). Increment 1 bounded design
  awaits a separate owner authorization.

- **Identifier.** D4-47 was confirmed unused before drafting (Assignment 12; not found in the governing or feasibility
  register at the reviewed objects, Assignment 13 §4). The last recorded D4-46 part is D4-46AT (feasibility register at
  `398c6eb`). A new number is used because the next suffix, "D4-46AU", is easily confused with authorization AU-9.
- **Where the affected decisions are recorded.** D4-46W to D4-46AT, including D4-46Z, AK, AL, AM and AN, are recorded
  only in the feasibility register (`phase-4-gate-b-feasibility`). The HS-01–24, RS-01–36 and PS-01–36 strategic
  directions and the Assignment 8–11 conclusions are recorded in no repository register. On adoption, a
  cross-reference entry is made in the feasibility register naming the exact adopted governing commit, the changed
  lines of authority and the surviving protections.

**Basis.**
- Assignment 11 report
  `Gate-B-D4-46-Assignment-11-Minimum-Effect-Preparation-Architecture-Feasibility-Investigation-Report.md`
  (51,265 bytes, SHA-256 `6ae37f94d1ea8bd64211e24e13f25fd91800de3f3fc49f6956592b90bbe8b00b`): **NO CREDIBLE PATH
  ESTABLISHED**, mandatory early stop at M2. No documented producer enforces the owner's deadline at the actual
  material initiation of the indispensable first recording write (check at 27 s, expiry at 30 s, write at 35 s).
- Assignments 8 (REVISIONS REQUIRED), 9 and 10 (RECONSIDERATION REQUIRED), with identities as verified in the
  Assignment 11 report §4.
- The owner's Assignment 12 commission (2026-12-17): acceptance of Assignment 11, selection of Option A, and the
  approved AD2 policy direction, including possible delayed physical initiation after valid admission.
- Assignment 13 report
  `Gate-B-D4-46-Assignment-13-Focused-Independent-Governing-Revision-and-Development-Resumption-Review.md`
  (47,088 bytes, SHA-256 `c09f3da22011e399f353f4cd5f851224cca73bd1efa628e7b8b6f7bf87a10a45`): **REVISIONS REQUIRED**,
  7 BLOCKING, 3 MAJOR, 1 MINOR, 2 implementation observations; accepted by the owner, with OD-12-1 to OD-12-4
  approved with specified modification (Assignment 14 commission, 2026-12-18).
- Assignment 15 report
  `Gate-B-D4-46-Assignment-15-Focused-Independent-Governing-Revision-Reverification-Report.md`
  (41,709 bytes, SHA-256 `f9a229ee1d97943bb67eeddb60e9ca01f6ed9ec45ecf7bd346f56fb323f6daa6`): **REVISIONS REQUIRED —
  narrow correction only**; GR-IR-01, 03 and 05–11 CLOSED, GR-IR-02 and GR-IR-04 PARTIALLY CLOSED, no new material
  finding; accepted by the owner (Assignment 16 commission, 2026-12-18).

| Part | Decision |
|---|---|
| **D4-47A** | Record the owner's acceptance of Assignment 11 (**NO CREDIBLE PATH ESTABLISHED**) and selection of Option A, and the owner's acceptance of Assignment 13 (**REVISIONS REQUIRED**) and approval of OD-12-1 to OD-12-4 with the exact modifications quoted in D4-47C, D, E and G. The conclusions of Assignments 8–11 are preserved; the owner's decisions change the governing authorization direction and do not invalidate those investigations. Preparation architecture investigation ends. |
| **D4-47B** | Adopt [execution-prerequisites supplement](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) Part B (Revision 2), with the amended Prerequisites 6 and 8, and Gate B plan Revision 8 (status and revision rows, §§4.6, 7, 10). Finite authority bounds the **AD2 logical admission decision** (D4-47C) and, only for the exact attended steps of D4-47E, the **step release decision**. A validly admitted AD2 operation may be accounted, dispatched and executed, and its effects may begin, after expiry; a validly released exact step may be dispatched, begin and complete later. Such delay is observed, classified and disclosed (supplement B.5); it is not claimed to be prevented. No continuing protection is relaxed. Revision 7 of the Plan, whose own status text reads "DRAFT — NOT APPROVED" and whose revision row reads "verification and acceptance pending", was accepted as part of the governing baseline `b2cbd58` by **D4-46U**; that wording is historical and the decision trail is not rewritten. |
| **D4-47C** | **AD2 admission timing (OD-12-1, approved with specified modification).** Owner-approved text: "For AD2 the expiry deadline governs one serialized logical admission decision. At that decision, under approved uncertainty u, t_A−u shall be at or after not-before and t_A+u at or before expiry. Bind authority, one-use claim, ordered effective withdrawal, continuing applicable facts, and exact scope and predecessor eligibility to that decision. Durable accounting must precede dispatch, may finish after expiry, and cannot establish an admission retrospectively. Failed or uncertain accounting permits no dispatch or reuse across restart and blocks potentially conflicting work until affirmatively classified." The decision also binds the current owner pin, a strictly increasing generation, the qualified clock state, complete predecessor discovery and potentially overlapping or conflicting operations (supplement B.3.4). Missing, invalid, unqualified or anomalous clock state refuses. An absent ADMITTED record alone never establishes that authority is unused or that nothing was dispatched; a recoverable spent or pending state, or an effective refusal fence, holds until authoritative reconciliation (B.3.6). The owner accepts late accounting, dispatch and physical commencement following valid AD2 admission. No ledger technology is prescribed. |
| **D4-47D** | **Host admission boundary and preventive nonreplay (OD-12-2, approved with specified modification).** Owner-approved text: "Use a host authority boundary outside guest-restorable state. Admit exact named stage/operation after required host observations, durably account, perform attributable bound dispatch, and admit at the guest only after exact medium and point-of-use binding plus preventive current authorization/nonreplay of the exact active dispatch and attempt. Do not re-evaluate expiry in the guest on the qualified new path. Refuse any governed effect before this proof, including direct invocation and copied or restored claim state." The trust chain is staged chronologically (supplement B.3.3; Prerequisite 6), and each stage applies as the operation's actual executing location and constituents require: host observations and authority verification, the logical admission decision, durable accounting and attributable bound dispatch apply to every AD2 operation; authority-medium construction and attachment and guest verification with preventive nonreplay apply when the operation, or a constituent, executes in a guest; point-of-use binding applies at the executing guest or host component; later export, preservation and cleanup verification follow. No stage requires an observation that only a later stage produces. A **host-executed** operation (for example non-destructive export) requires its own exact admission and scope, durable accounting, attributable host dispatch binding, exact input, source, destination and target identity, preventive one-use and nonreplay enforcement before its governed effects, and continuing eligibility, resource, custody and predecessor controls, and verifies the applicable originating guest, record, medium and evidence chain of its inputs; it requires no guest medium or guest admission of its own, and the originating chain never substitutes for its own admission and dispatch (B.4.4). In the guest, preventive operation-level and dispatch-level nonreplay applies to every guest-executed operation, recording or not; for an operation with no frozen recording schedule, the nonreplay of "the exact active dispatch and attempt" is that of the operation's single admitted execution under its active dispatch, and no recording-attempt claim is invented for it; each recording constituent additionally requires its eligible, unconsumed enumerated recording-attempt claim before its corresponding effect, and no route reaches a recording effect without it (B.4.2). Recording binds the frozen schedule, enumerated attempts and expected members; non-recording preparation and non-destructive export or preservation bind their actual named stage, inputs, targets, output population and provenance (B.3.1). Separate admissions, input and evidence joins are maintained. Checks at export supplement prevention and never replace it. Cancellation of an unclaimed dispatch right and its first release or claim have one ordered winner across every construction, attach, start, host-dispatch and alternative executor path (B.4.1). Release for authority-medium construction or attachment is a first release: thereafter the operation is previously dispatched and outstanding, requires execution exclusion and settlement, and is never cancelled as unclaimed, even if no guest has started; unclaimed cancellation means that no dispatch constituent was released or claimed (B.4.1, B.7.2). Until the new route's dependent controls are composed and released it stays disabled, unavailable or synthetic-only and existing safeguards stay in force (B.12). The anti-replay transport and claim storage are not selected here. |
| **D4-47E** | **Attended infrastructure, retirement and recovery steps (OD-12-3, approved with specified modification and explicit additional owner approval).** Owner-approved text: "Only for each separately authorized, exactly identified, owner-invoked or owner-attended AD1, AD5 or AD6 step enumerated under the approved procedure, finite authority bounds a recorded and non-replayable step release decision, conservatively timed and ordered against effective withdrawal. An already released exact step may be dispatched, begin and complete later. No subsequent step is covered. Pending unclaimed work is withheld on withdrawal; claimed or uncertain work requires affirmative exclusion and settlement. Exact target, exclusive control, protected resources and any destructive eligibility including independently verified custody shall remain valid through the destructive operation; loss or inability to assure them forbids enabling it. No uncertain destructive step is repeated. AD6 reconciliation itself is observe-only; a corrective mutation requires separate fresh exact authority." The owner expressly accepts delayed dispatch, physical commencement and completion after a valid exact-step release decision, including commencement after a withdrawal request but before affirmative execution exclusion. The owner does not accept loss of continuing destructive-operation eligibility, loss of required independent evidence custody, unrestricted automation, reuse of an earlier release for another step, manual attendance as a substitute for technical prevention, repetition of an uncertain destructive operation, or unrelated recovery under an earlier authorization (supplement B.11). No hard deadline applies to the later invocation of a validly released step. Domains are assigned by operation (B.2): authority-medium construction and attachment and any VM start that releases an AD2 dispatch right are **AD2**, whoever performs or attends them; AD1 is reserved for independent infrastructure steps; AD5, AD6 and AD3 remain separate; mixed operations are enumerated by constituent. Operations outside this exact scope keep the existing requirements and, where they cannot meet them, remain held. |
| **D4-47F** | **Supersession, in scope only.** (1) **D4-46Z** and **D4-46AM**: their requirement that authority be valid at actual physical initiation is superseded only within the exact scope of a validly admitted AD2 operation (D4-47C, D) and of an exact attended AD1, AD5 or AD6 step validly released under D4-47E. Retained: fail-closed owner state at the decision; conservative clock treatment (both endpoints with `u`); no new admission or release after expiry or effective withdrawal; prevention of an invalid new claim; resource and eligibility protection; the distinction between new effects and settlement of initiated ones; empirical observation never substitutes for an enforceable bound where one is still required; the non-approval of the original two-hour margin. The deferred numerical windows of D4-46AM are replaced by the expected execution period stated in each record (supplement B.8). Everywhere else D4-46Z and D4-46AM apply unchanged. (2) **D4-46AK**: its guest expiry re-evaluation is replaced on the qualified new AD2 path only; the epoch-commitment mechanism preference lapses with Revision 3 (D4-47G). Retained: authenticated activation, attributable attachment, exact identity, refusal of replay, launch interruption, terminal attempts and host attachment recovery. (3) **D4-46AL**: retained in full, including exclusive reconciliation ownership, affirmative external finality and fresh exact corrective authority. (4) **D4-46AN**: retained, expressly: strictly increasing, current owner-pinned authority for each separately authorized operation, one operation per approval, and complete predecessor discovery (supplement B.3.1, B.3.4). (5) **D4-46AO**, **AP**: retained (one-independent-loss custody; enduring independently verifiable history). Strategic directions are changed only as listed individually in the supporting report §5; all others are retained. No other decision is superseded. |
| **D4-47G** | **Incremental engineering methodology (OD-12-4, approved with specified modification).** Owner-approved text: "Replace the comprehensive design-acceptance gate with a coordinated sequence of separately released increments. Before enabling each increment's implementation, independently review its bounded design note for governing boundaries, safe intermediate state and discriminating controls, then obtain explicit owner release. Independently review the implementation with the affected regressions. Correct only material defects and dependencies. Keep final integrated review before persistent/formal release and separate formal results review." For each increment: (1) bounded design note; (2) focused independent design checkpoint (governing boundaries, safe intermediate state, essential protections, discriminating acceptance criteria); (3) explicit owner implementation release; (4) authorized implementation and testing; (5) focused independent implementation review with affected regressions; (6) owner disposition and any targeted correction of material defects and dependencies. No duplicate comprehensive design round, no standing design commission for routine engineering choices, and no automatic release after any review or test. Revision 3 remains an unaccepted historical reference and is not resumed; Revision 4 is not commissioned. The D4-45H and D4-46C requirement for independent acceptance of safety-critical design boundaries before implementation is met by step (2) and the owner release in step (3), increment by increment. D4-46AF's single coordinated implementation assignment is replaced in release granularity only; its independent review of the complete composition is retained as the final integrated review before persistent or formal release, followed by the separate formal results review. Empirical qualification, persistent prerequisite observations, AU-9 formal execution and Gate B acceptance are separately released in that order; AU-9 gates formal execution only. |
| **D4-47H** | **Findings.** The engineering register is unchanged: 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). SD-IR-01 to SD-IR-07 remain PARTIALLY CLOSED, and E-1 to E-19 remain NOT VERIFIED. Nothing is closed, removed or downgraded, and no readiness or qualification credit is given. GAS-P4-007 is carried forward as a historical nonblocking regression item, still PARTIALLY CLOSED, with targeted follow-up only on recurrence or new attributable evidence. A superseded requirement cannot certify an implementation or close a finding; closure needs independent review of implemented work. |
| **D4-47I** | **Authority.** D4-47 authorizes no implementation, empirical verification, persistent preparation, recording, export, cleanup, retirement, storage acquisition, AU-9 execution, Gate C or WP2 work. Each increment, each empirical qualification, each persistent observation, AU-9 and Gate B acceptance requires its own separate owner release. |

**Holds (unchanged by this decision; status after adoption):** Gate A ACCEPTED; Architecture C RETAINED WITH
SPECIFIED CONDITIONS; D4-45 engineering REVISIONS REQUIRED; D4-45H design required, subject to adopted D4-47
supersession and surviving obligations (met increment by increment as D4-47G provides); Revision 3 UNACCEPTED;
Revision 4 NOT COMMISSIONED; D4-47 ADOPTED (2026-12-18); GR-IR-01 to GR-IR-11 CLOSED (Assignment 17); Gate B
UNACCEPTED; Increment 1 bounded design AWAITING SEPARATE OWNER AUTHORIZATION; persistent preparation HOLD; corrective implementation NOT AUTHORIZED; empirical verification NOT
AUTHORIZED; storage acquisition NOT AUTHORIZED; AU-9 NOT AUTHORIZED; Gate C NOT AUTHORIZED; WP2 HOLD; implementation
transfer DEFERRED; additional expenditure NOT AUTHORIZED.

---

## Adopted decision (owner, 2026-12-21): D4-48 WP1 Gate B targeted governing reconciliation

**Status: ADOPTED (owner, 2026-12-21; documentation-only adoption under D4-46 Assignment 32).** Prepared by the
builder (Claude Code) under D4-46 Assignment 30 (2026-12-20), a documentation-only governing revision, and
supplementally aligned before adoption under the owner's Assignment 30 supplemental commission (2026-12-20) to record
the owner's explicit prospective policy disposition (D4-48F(7)) and prospective interpretation of PS-22 (D4-48F(8)).
This entry had no effect until a focused independent governing review was separately commissioned and completed, the
owner approved the exact revised text, and a separately authorized documentation-only adoption published it; those
conditions were met on 2026-12-21 (adoption record below). Owner approval of the reconsideration directions and
acceptance of the drafting memorandum are policy decisions, not adoption of this entry.

**Adoption record (administrative, D4-46 Assignment 32, 2026-12-21).**
- **Independent review.** Assignment 31 report
  `Gate-B-D4-46-Assignment-31-Focused-Independent-Governing-Reconciliation-Review-Report.md` (33,299 bytes, SHA-256
  `7b11ee8bd2fa25620bb9e19c4f9bea4a735a700cb8620e1b45d99116dc426f55`): **ACCEPT — READY FOR OWNER GOVERNING ADOPTION
  CONSIDERATION**. It verified 21 of 21 input identities and 45 of 45 governing difference hunks, found AR-01 to AR-14
  satisfied, Q1 to Q10 aligned, U-1 to U-6 appropriately dispositioned, all nine B+2 conditions accounted for and
  QD-01 to QD-18 consistent, and identified no material governing defect, no material owner-policy conflict and one
  nonblocking observation. The owner accepted Assignment 31 as completed independent governing review and accepted
  its verdict. These results are Assignment 31's, not this adoption's.
- **Nonblocking observation (Assignment 31 §23; supplement B.9.1(7)).** The owner accepted the independent
  interpretation: referral of an invisible restoration risk for owner disposition is escalation only and does not
  authorize proceeding, and a materially weaker continuity boundary requires further explicit owner policy
  disposition. No documentary correction was made; the B.9.1 wording is unchanged.
- **Approved revision.** The owner approved the exact supplementally aligned package independently reviewed by
  Assignment 31 (Assignment 30 `Supplemental-Alignment` folder):
  - `Proposed-PHASE-4-DECISIONS.md`: 139,169 bytes, SHA-256
    `adb224adf454e9fc485c11a00e39efb78f350aef493d939d9ed5c33321c3d131`;
  - `Proposed-PHASE-4-WP1-GATE-B-PLAN.md`: 80,240 bytes, SHA-256
    `575a682145389f5742b678b952ebf45e8d04ca290037f9c4f5687a0d3c837b11`;
  - `Proposed-PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`: 98,534 bytes, SHA-256
    `b81a57182f612ba360c4751de3f807eea05acc4f78489ce9bc89cf7d353b06a8`;
  - `Gate-B-D4-46-Assignment-30-Governing-Supersession-and-Traceability-Ledger.md`: 41,961 bytes, SHA-256
    `b0012b8a9fde7655b2c7ecd4d51ab24fb799ba881f1b3e27c847b2702a659f26`;
  - `Gate-B-D4-46-Assignment-30-Proposed-Governing-Changes-and-Adoption-Scope.md`: 128,428 bytes, SHA-256
    `78cd66a232e31a222d75ba22c9994a5f4e4b1085d9610c0815e8091851f1d913`.
- **Adopted text.** This register, [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) Revision 9 and
  [`PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) Revision 3 are the
  three approved files with administrative adoption changes only (status labels, the adoption date, this record and
  adoption cross-references), within the adoption scope of the Proposed Governing Changes and Adoption Scope §§3–5.
  No normative requirement is changed; D4-48A to D4-48L are unchanged. The Architecture C boundary contract stays at
  Draft 8, unchanged. The executable baseline stays `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`; documentation adoption
  establishes no new executable baseline.
- **Express supersession of the external B+2 direction (U-4).** The owner expressly supersedes the mandatory
  preferred B+2 continuity-anchor provider and per-transition mechanism direction of the owner's Assignment 23
  supplemental authorization, within the precise scope of D4-48G. That authorization followed the Assignment 23 Owner
  Decision Memorandum (11,681 bytes, SHA-256 `77f141f00ac4a412d0fc8a2c7be357f2a3416b11fb50c6e709faf2092e319523`) and
  Supplemental Owner Decision Memorandum (12,250 bytes, SHA-256
  `730a1988d24522079679ee272c26190efecbc4d7aff12c57815b2c3d51947369`); its nine conditions are quoted in the
  supersession and traceability ledger §4. The controlling requirement is the mechanism-neutral continuity policy of
  D4-48G and supplement B.9.1: independently trustworthy current history; independently discoverable
  outstanding-operation knowledge; persistence of the strongest applicable mandatory hold; applicable prevention or
  refusal across restoration; no restored positive execution authority; authoritative ordering; preventive
  nonreplay; truthful exclusion and settlement; separation of owner authorization from host advancement; applicable
  independent qualification; and the privacy and expenditure restrictions. This supersession waives no indispensable
  continuity outcome. If B+2 is later selected, all nine approved B+2 conditions apply to that selection. No B+2 or
  alternative continuity mechanism is selected, configured, qualified or procured. The Assignment 23 owner records
  themselves are unchanged.
- **Owner policy disposition.** The adoption includes D4-48F(7), resolving U-1, and D4-48F(8), recording the owner's
  interpretation of PS-22 (U-2). The complete original HS, RS and PS strategic-direction texts were not recovered or
  verified; this adoption does not change that historical limitation.
- **Adopted commit.** The `phase-4` commit that publishes this adoption is identified in the D4-48 cross-reference
  entry of the feasibility register (`phase-4-gate-b-feasibility`), which also records the scoped supersession.
- **Effect.** Adoption changes only D4-48's governing status and, within D4-48G, the external B+2 direction recorded
  above. It releases nothing (D4-48L). The adopted Development Resumption Plan remains controlling in its scope, and
  its consequential planning revision requires separate authority (D4-48J).

**Identifier.** D4-48 was confirmed unused before drafting: it does not occur in the governing register (blob
`25233c2c…`), the feasibility register (blob `85d9a2a1…`) or any document under `docs/` on any local branch, and it
does not occur in the D4-46 assignment records. The last recorded decision is D4-47 (parts A–I).

**Basis.**
- Assignment 29 report
  `Gate-B-D4-46-Assignment-29-Focused-Independent-Alternative-B-D1-Design-Checkpoint-Report.md` (64,667 bytes,
  SHA-256 `0c7464bc22633e267b2156205636fe0015152db3e8193218159747cb29dbedcb`): **RECONSIDER — OWNER ARCHITECTURAL
  DISPOSITION REQUIRED**. The owner accepted it as completed independent work and accepted its verdict, and declined
  D1 acceptance.
- The owner's approval of reconsideration directions AR-01 to AR-14. The owner approved AR-01 to AR-03 directly. The
  Assignment 30 commission records all fourteen as owner-approved.
- `Phase-4-Gate-B-Proposed-Governing-Reconciliation-Memorandum.md` (63,831 bytes, SHA-256
  `74a4ae379e5a21279bb343736a7f3540d0a29ca343e9d865ce2d5bb814441e05`): accepted by the owner as the drafting basis, not
  as governing text. Its candidate requirements Q1–Q10 are implemented in supplement Revision 3.
- The owner's Assignment 30 commission (2026-12-20), which authorized preparation of exact proposed revisions only.
- The owner's Assignment 30 supplemental commission (2026-12-20), which approved an explicit prospective policy
  disposition of three subjects (D4-48F(7)) and a prospective interpretation of moderate owner participation
  (D4-48F(8)), and authorized documentary alignment only. It is a new owner policy decision. It is not a finding that
  the original HS, RS or PS wording was recovered or verified, and no earlier review verified or accepted it.
- Supporting identities and the clause-level supersession ledger are recorded in
  `Gate-B-D4-46-Assignment-30-Governing-Supersession-and-Traceability-Ledger.md` and its completion and identity
  record.

| Part | Decision |
|---|---|
| **D4-48A** | **Record.** Record the owner's acceptance of Assignment 29 (**RECONSIDER — OWNER ARCHITECTURAL DISPOSITION REQUIRED**), the declined D1 acceptance, the owner's approval of AR-01 to AR-14 and acceptance of the reconciliation memorandum as drafting basis. Alternative B remains proposed and not adopted. Assignment 28 and 29 results are preserved unchanged: 21 PASS, 3 FAIL (C12, C21, C22) and 0 NOT VERIFIED. Revision 3 of the Increment 1 design note remains an unaccepted historical reference. Revision 4 is not commissioned. Architectural development and routine correction remain suspended. Cumulative architectural nonconvergence history is preserved and not reset. |
| **D4-48B** | **Adopt, on adoption of this entry,** [execution-prerequisites supplement](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) Revision 3 and Gate B plan Revision 9. The changes apply to the **revised AD2 route** (supplement B.0), which replaces the never-implemented Revision 2 formulation of the new AD2 route. **Existing-route** safeguards remain in force and unchanged until the revised route is qualified and separately released (B.12). The Architecture C boundary contract stays at Draft 8, unchanged. Formal proof populations, required actual behavior, evidence classifications, acceptance thresholds, schedules, the AU table and independent review requirements are unchanged. |
| **D4-48C** | **Trust boundary, attended initiation and isolation (AR-01, AR-02, AR-03; supplement B.1.1, B.8, B.10).** The owner and explicitly designated host administrators are trusted to follow approved procedures. Deliberate privileged administrative circumvention is outside the verification threat model, consistent with contract A-8. Administrative privilege alone never constitutes governed-effect authority. Protection continues against operator error, software defects, interruption, unauthorized reachable entry points, restored state, invalid evidence and foreseeable faults. Each ordinary verification operation requires an attributable attended authorization and release. Bounded unattended execution is permitted only within the frozen released scope. Continuous physical attendance is not required. Reconciliation is attended, and subsequent work is separately authorized. Release may be delegated only to a specifically designated administrator under an explicit, recorded, bounded owner-approved delegation. Production resources, unrelated host data and unauthorized installations are structurally excluded. Verification uses isolated synthetic environments and explicitly eligible verification resources only. |
| **D4-48D** | **One operation per release; exact authority; optional AD2 time restriction (AR-07, AR-08; supplement B.3.1–B.3.7, B.4, B.5).** Each ordinary AD2 operation has a distinct, immutable, authenticated, owner-approved authority record with frozen scope and enumerated constituents and attempts. It is initiated by one attributable attended release with a unique one-use release identity and a strictly increasing release generation, ordered against effective withdrawal in the authoritative order. The decision binds the actual decision-time applicability of the required facts, and durable accounting precedes dispatch. **Serialization:** at most one ordinary AD2 operation is outstanding or unresolved in the controlled verification workspace. This never prevents genuine AD3 product concurrency or a required concurrent-service proof within one released operation. Separately authorized protective actions and observe-only AD6 remain available, with no circular settlement, export or custody prerequisite (B.3.2). **Time restriction:** for ordinary AD2 on the revised route only, the universal mandatory finite not-before and expiry window is replaced by an attended one-use release with a mandatory expected execution period and escalation. A record may impose a finite not-before, a finite expiry or both, applied conservatively with a qualified clock and approved uncertainty at the actual release, both endpoints inclusive. Explicit absence must be stated in the record and is distinguishable from a missing or malformed field, which refuses. The optional time restriction and the replacement of the current owner pin rest on the owner's explicit prospective policy disposition D4-48F(7)(a) and (b). Explicit absence of a finite time restriction does not constitute indefinite entitlement, unrestricted dispatch, standing unattended permission, repeated admission, automatic resumption or authority expansion. The owner's acceptance of late accounting, dispatch and physical commencement after a valid admission (OD-12-1) is retained. The exact finite attended step release of AD1, AD5 and AD6 (D4-47E, B.11) is unchanged. All formal proof timing and correlation requirements are unchanged. |
| **D4-48E** | **Withdrawal, cancellation, exclusion, settlement and attended reconciliation (AR-09, AR-10; supplement B.3.6, B.4.1, B.7, B.9).** B.4.1 and B.7.2 are retained unchanged, and the independently established B2 closure is preserved. Cancellation and the first constituent release or claim have exactly one ordered winner. A released or claimed medium construction or attachment is outstanding even if no VM starts. A withdrawal request, a VM Off observation, detachment, absence or expiry never proves exclusion or settlement. Affirmative execution exclusion and affirmative operational settlement remain distinct. Observe-only AD6 reconciliation remains separately authorized. Lost positive execution authority is never reconstructed or reused. Uncertain accounting or a mandatory refusal is never cleared by cancellation alone, a matching restored record, a late confirmation or the absence of an outstanding record. Corrective mutations require separate applicable authority. |
| **D4-48F** | **Supersession, in scope only.** (1) **D4-47C:** on the revised route only, its universal finite AD2 window and its binding of the current owner pin are replaced by D4-48D. Retained: the OD-12-1 owner-approved text wherever a time restriction is imposed; exact authority, one-use claim, ordered effective withdrawal, continuing applicable facts, exact scope and predecessor eligibility at the decision; durable accounting before dispatch; no retrospective admission; refusal through failed or uncertain accounting. D4-47C continues to govern the existing route. (2) **D4-47D:** retained, except that the required owner authority channel and its currentness on the revised route follow D4-48D and D4-48G, and verification resource protection is narrowed only by D4-48H(3). Retained: staged binding, host and guest distinction, every recording attempt, exact attachment, direct-entry refusal, the dispatch winner and history, and preventive nonreplay. (3) **D4-46Z** and **D4-46AM** (feasibility register), beyond D4-47F(1): for ordinary AD2 on the revised route only, the requirement of a finite, enforced deadline at the decision becomes optional where the record states explicitly that none is imposed, within the limits of (7)(a). Retained: conservative clock treatment wherever a time restriction is imposed; fail-closed state at the decision; no new admission after effective withdrawal or an imposed expiry; prevention of an invalid new claim; resource and eligibility protection; the new-effect versus settlement distinction; non-approval of the two-hour margin. (4) **D4-46AN** (feasibility register; retained expressly by D4-47F(4)): its requirement of "fresh, strictly increasing owner-pinned authority for each separately authorized ordinary transition" becomes, on the revised route, fresh strictly increasing ordered release authority with a unique one-use release identity for each separately authorized operation, within the limits of (7)(b). Retained: one operation per approval, no multi-operation authority and complete predecessor discovery. (5) **D4-46AR:** retained; revised record fields distinguish explicit absence of a time restriction from a missing or malformed field; no schema is selected. (6) **D4-46AE**, **AP** and **X:** retained. The independent currentness of D4-48G addresses restoration without mandating a machine ledger per transition. (7) **Explicit prospective owner policy disposition (U-1).** The individual wording of RS-01–36 and PS-01–36, and the original wording of HS-01–24, was not available to Assignment 30. It has not been recovered or verified, and no wording is reconstructed here. On 2026-12-20 the owner approved, as a new, explicit and prospective policy disposition limited to three subjects, that earlier strategic directions are superseded only to the extent that they conflict with the following changes, and that absence of the original wording no longer, by itself, keeps these changes inoperative. (a) **Ordinary AD2 time restriction:** for ordinary AD2 on the revised route only, universal mandatory finite not-before and expiry requirements are replaced by the attended one-use release model of D4-48D. A record may expressly impose a finite not-before, a finite expiry, both, or explicitly no time restriction. Each imposed endpoint is applied conservatively, using the qualified clock and approved uncertainty at the actual release decision. Missing, invalid, malformed or ambiguous time-restriction information refuses. The mandatory expected execution period and escalation requirements are retained. Explicit absence of a finite time restriction does not constitute indefinite entitlement, unrestricted dispatch, standing unattended permission, repeated admission, automatic resumption or authority expansion. (b) **Current owner pin:** for ordinary AD2 on the revised route only, the universally required independently mutable current owner pin is replaced by the exact authenticated owner-approved authority and ordered attended release requirements (D4-48D; supplement B.3.4). Retained: exact approved bytes and digest; authenticated authorizer and attributable releasing actor; applicable bounded delegation; unique one-use release identity; strictly increasing applicable release generation; authoritative ordering of effective release and withdrawal; actual decision-time applicability of required facts; independently trustworthy history and currentness; complete predecessor discovery; durable accounting before dispatch; preventive nonreplay and direct-entry refusal; immutable witnessed enrolment requirements; refusal through uncertainty; persistent mandatory holds and separate reconciliation. This change does not allow the executing component to grant or enlarge its own authority, and it does not waive actual point-of-use identity or continuing eligibility. (c) **Narrow detective-protection exception:** universal preventive mutation-protection requirements for verification intermediates are superseded only within the strictly bounded exception of D4-48H(3) and supplement B.10.2 (memorandum Q7): specifically identified disposable, non-enabling intermediates within structurally confined synthetic verification resources, with every B.10.2 condition satisfied together and independently reviewed. Not relaxed: preventive authorization protection; preventive nonreplay; direct-entry refusal; protected-target and wrong-target mutation protection; actual executable and productive-input authenticity; truthful origin of enabling completion evidence; hard resource ceilings, floors and headroom; production isolation; continuing custody; destructive eligibility; product and formal evidence requirements. No transient interference capable of producing an indistinguishably false result qualifies. **Common limits:** the AD1, AD5 and AD6 finite attended step-release requirements (D4-47E; supplement B.11), all formal proof timing requirements and every existing-route safeguard are retained. Earlier HS, RS and PS directions remain effective except to the precise extent of conflict with (a), (b) or (c). There is no blanket repeal. No further supersession is inferred from the absence of historical wording, and any material conflict outside these three subjects requires separate owner disposition. This disposition is not a finding that any original wording was recovered or verified, and no earlier review verified or accepted it. It authorizes no operational use of the revised route before independent review, applicable qualification and separate owner release (D4-48J, D4-48L). Until adoption of this entry, the adopted governing baseline and all nine B+2 conditions remain effective. (8) **Strategic directions.** HS-06, and the authority-timing parts of PS-06, PS-16 and PS-21, take no further change beyond D4-47F except as (3) and (7)(a) provide. RS-08, RS-10, RS-12, RS-15, RS-26 and RS-27 are amended only as (3), (4) and (7) provide. Any other HS, RS or PS direction is superseded only to the precise extent, if any, that its unavailable original wording conflicts with (7)(a), (7)(b) or (7)(c); no such direction is identified from its wording, and no conflict is asserted or inferred. Retained: the elapsed-time versus prevention distinction, ordered withdrawal, affirmative exclusion and closure, expected periods and progress, RS-15's requirement that cancellation needs affirmative exclusion, and the prohibitions of unrestricted unrelated work, indefinite entitlement and cancellation on unverified absence. PS-08 is retained in full. Every other HS, RS and PS direction is retained, including PS-22 (moderate owner participation), PS-23 (durable trustworthy history), HS-10–17 and the separate owner releases of HS-24, RS-36 and PS-36. **PS-22 interpretation (U-2):** the owner accepts attended release of each ordinary operation, with bounded delegation to specifically designated administrators (D4-48C; supplement B.1.1), as consistent with the revised operating model. This is a prospective owner interpretation of the intended participation burden. It is not recovery or verification of PS-22's original wording, and the engineering proportionality objective is retained. The known historical traceability and the unavailable original wording are recorded in the supersession and traceability ledger. There is no blanket repeal. (9) **Not superseded:** D4-47A, D4-47E, D4-47G, D4-47H and D4-47I; D4-46AA, AB, AC, AD, AL, AO and G; D4-46Y, AE, AQ and AR in principle; every other decision. D4-47B and D4-47F remain historically accurate and are extended in scope only by this entry. |
| **D4-48G** | **Independent continuity (AR-11; supplement B.3.2, B.9.1).** The required independently trustworthy outcomes are retained. Authority and operational history and outstanding-operation knowledge must be current and independently discoverable. The strongest unresolved hold persists across restoration. Restoration never restores execution authorization. Uncertainty or missing independent currentness refuses. Planned restoration is controlled; foreseeable inadvertent restoration is protected against; unauthorized and replayed governed effects are prevented; exclusion and settlement are truthful. **B+2 direction:** on adoption of this entry, the owner-approved B+2 direction ceases to be the required preferred provider and per-transition mechanism. It is replaced by the mechanism-neutral requirements of B.9.1. That permits consideration of an operation-level mechanism but does not establish that one satisfies them. **Until adoption, all nine B+2 conditions remain effective. If B+2 is later selected, all nine apply to that selection.** Disposition of the nine conditions on adoption: (1) dedicated public repository: no longer mandatory for alternatives; no new disclosure approval. (2) least-privilege dedicated credential: retained as a general objective for any credential-bearing method. (3) server-enforced reference protection: not required universally; independently trustworthy history and currentness, and prevention or refusal across rollback and unauthorized record change, are retained; voluntary executor restraint and restorably co-located records are excluded; any weaker boundary needs further explicit owner policy disposition. (4) external data allowlist and privacy: retained; no genealogy data, evidence, authorization contents, source, resource identities, credentials or secrets are published; externally visible continuity metadata is limited to the already permitted minimum unless separately approved. (5) separation of owner authority from host advancement: retained fully. (6) defensible transition and confirmation across ambiguity, loss, restoration and repeated recovery interruption: mandatory outcomes and an ordered exclusive release are retained; fewer machine transitions are permitted only where these compose across failure and recovery. (7) fail-closed with separately authorized protective acts: retained fully. (8) separate empirical anchor qualification: E-20 remains proposed, unadopted and NOT VERIFIED; any selected mechanism needs its own qualification and applicability disposition. (9) no additional expenditure and no subscription upgrade: retained fully; a cost dependency stops the activity. If no mechanism demonstrably satisfies B.9.1 and the rest of Part B, the activity stops; continuity is never waived. No continuity mechanism is selected, configured, qualified or procured. |
| **D4-48H** | **Resources, custody, detective exception and legitimate execution ownership (AR-04, AR-12, AR-13, AR-14; supplement Prerequisite 8, B.4.4, B.4.5, B.10, B.10.1, B.10.2, B.11.3).** (1) **Resources:** B.10.1 is unchanged. That means the 140 GiB preparation workspace ceiling, the 30 GiB host free-space floor, 5 GiB headroom within the ceiling, at most one active verification guest, and any stricter authenticated bound. Enforcement is preventive across transient, cumulative and retained allocations. Risk classification never permits retrospective-only enforcement. No storage acquisition is assumed or authorized. (2) **Custody:** Prerequisite 8 and B.11.3 are unchanged. That includes independently verified protection of the complete required retained population against one independent destination failure through actual destructive effects, separately authorized AD5 retirement, continuing eligibility, authenticated receipts, exact target identity and retention of unresolved sources. No new cleanup, export, evidence movement, destructive operation or relaxed custody threshold is authorized. (3) **Detective exception:** detective protection is permitted only under B.10.2, within the limits of the owner's prospective policy disposition D4-48F(7)(c). It covers only a specifically identified disposable, non-enabling intermediate in structurally confined synthetic resources, where interference is reliably detected and rejected before any reliance. It never applies to safety-critical mutations, protected targets, authorization, nonreplay, enabling completion evidence, resource limits or custody. (4) **Legitimate execution ownership:** the holder-owned execution benefit is retained as a requirement: authorized executing components alone perform their governed effects. Preventive refusal is required at actual direct and alternate entry points, together with one-use controls and truthful origin of enabling completion evidence (B.4.5). Alternative B is not adopted, and no replacement mechanism is prescribed. |
| **D4-48I** | **Product and formal evidence (AR-05, AR-06).** All ten Architecture C invariants (INV-1 to INV-10) and the trust assumptions A-1 to A-8 are preserved, and Draft 8 is unchanged. Accepted product functionality, Phase 0–3 behavior and Gate A acceptance are unchanged. The formal proof obligations, required observations, platform requirements, actual effects, timing and correlation requirements, clone lineage, exact artifact identities and evidence classifications are preserved. Harness self-report, synthetic rehearsal, documentation and analytical assertion never replace actual formal evidence. |
| **D4-48J** | **Transition and methodology (supplement B.12; D4-47G).** The revised route stays disabled, unavailable, synthetic-only or equivalently fail-closed until its composed controls are independently reviewed, qualified where required and separately released. Existing active-path guards, including expiry checks, stay unchanged until replaced under qualification. There is no weaker direct-entry route through legacy or test code. D4-47G is retained unchanged: an independent design checkpoint before each implementation release, implementation review with regressions, final integrated review and independent formal results review. The adopted Development Resumption Plan remains controlling in its scope. Its consequential planning revision, proposed in the Assignment 30 governing-impact addendum, takes effect only through separate authority after adoption of this entry and a bounded architectural assessment. |
| **D4-48K** | **Findings and registers (unchanged).** Assignment 29's verdict and dispositions stand. D1-IR-01 and D1-IR-05 are PARTIALLY CLOSED — BLOCKING. D1-IR-02, 03, 04, 06 and 07 are CLOSED. B2 is CLOSED. B1, F1, F2 and L1 are PARTIALLY CLOSED — BLOCKING. The engineering register stays at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59). SD-IR-01 to SD-IR-07 remain PARTIALLY CLOSED. GR-IR-01 to GR-IR-11 remain historically CLOSED. GAS-P4-007 remains a historical nonblocking residual. E-1 to E-19 remain NOT VERIFIED, and E-20 remains proposed, unadopted and NOT VERIFIED. No obligation is retired because a mechanism ceases to be mandatory. A governing amendment closes no design finding and gives no readiness, qualification or closure credit. |
| **D4-48L** | **Authority.** D4-48, proposed or adopted, authorizes none of the following: architectural design, mechanism selection, implementation, tests, empirical qualification, persistent preparation, operational execution, credential or continuity-service activity, evidence export, retirement or cleanup, storage acquisition, expenditure, AU-9, Gate B acceptance, Gate C or WP2 work. Its adoption requires a separately commissioned focused independent governing review, owner approval of the exact text and a separately authorized documentation-only adoption. Each later activity requires its own separate owner release. |

**Holds (status after adoption):** Phases 0–3 ACCEPTED; Gate A ACCEPTED; Architecture C RETAINED WITH SPECIFIED
CONDITIONS; D4-47 ADOPTED, historically preserved and superseded only within D4-48's express scope; D4-48 ADOPTED
(2026-12-21); mandatory preferred B+2 mechanism direction SUPERSEDED within D4-48G's express scope; B+2 NOT SELECTED
OR QUALIFIED, with all nine conditions applying if it is later selected;
Alternative B PROPOSED — NOT ADOPTED; D1 NOT ACCEPTED; Gate B NOT ACCEPTED; architectural development SUSPENDED;
routine correction SUSPENDED; implementation transfer DEFERRED; persistent preparation HOLD; WP2 HOLD; operational
execution NOT AUTHORIZED; empirical qualification NOT AUTHORIZED; AU-9 and Gate C NOT AUTHORIZED; additional
expenditure NOT AUTHORIZED.

---

## Adopted decision (owner, 2026-12-21): D4-49 WP1 Gate B supervised hosted verification and partial-acceptance path

**Status: ADOPTED by the owner on 2026-12-21 (D4-46 Assignment 34, corrected under Assignment 36; independently reviewed by Assignments 35 and 37;
adopted under Assignment 38).**

**Adoption record (administrative, D4-46 Assignment 38, 2026-12-21).**
- **Independent review.** Assignment 35
  `Gate-B-D4-46-Assignment-35-Focused-Independent-Supervised-Gate-B-Governing-Review-Report.md` (14,550 bytes,
  SHA-256 `91d47443fb1101b66b194472e030e799f05618db0c876ba52892e8ad528e8624`): CORRECTIONS REQUIRED (findings 35-01 to
  35-06), retained as historical. Assignment 37
  `Gate-B-D4-46-Assignment-37-Focused-Governing-Correction-Reverification-Report.md` (7,905 bytes, SHA-256
  `52c5843e61cc20dbe75b10d2cfc498e2bd0a6ae5ae7c8942d7ffe86e55ab3170`): **ACCEPT — READY FOR OWNER GOVERNING ADOPTION
  CONSIDERATION**; all six findings closed at the documentary gate and no new material defect. The owner accepted
  Assignment 37 and its verdict. These results are the reviewers', not this adoption's.
- **Approved texts.** The owner approved the exact Assignment 36 package and DRP Revision 2:
  - `Gate-B-D4-46-Assignment-36-Corrected-Supervised-Gate-B-Governing-and-Plan-Simplification-Package.md`: 54,613
    bytes, SHA-256 `c4f64045c6c1cfefc3b64e9aee83b54159c2b210a37914420dcd9f949bba8928`;
  - `Gate-B-D4-46-Assignment-36-Corrected-Proposed-Development-Resumption-Plan-Revision-2.md`: 13,463 bytes, SHA-256
    `e1f0e206e31fa9fcdfaa675e0715bdd1207fe0ed9149f2407448c96f71eaeb32`;
  - with `Gate-B-D4-46-Assignment-36-Correction-and-Identity-Record.md`: 8,955 bytes, SHA-256
    `aaec6a5680a70d242e050fe418d0e5e66545cf99bf84b6e5bb029a0c42541974`.
- **Adopted text.** This register, [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md) Revision 10 and
  [`PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) Revision 4 are the
  base texts with package amendments R-1, R-2, S-1 to S-7 and P-1 to P-7 applied exactly, plus administrative
  adoption changes only (status labels, the adoption date, review and adoption references, the register notice and
  this record). D4-49A to D4-49K are unchanged. The Architecture C boundary contract stays at Draft 8, unchanged. The
  Engineering Design Instructions are unchanged. The executable baseline stays
  `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`; documentation adoption establishes no new executable baseline.
- **Controlling development plan (D4-49I).** DRP Revision 2 is the Assignment 36 file identified above, preserved
  unmodified outside the repository; its own "PROPOSED — NOT ADOPTED" status line is historical wording, and this
  record is its adoption. The Assignment 18 DRP (44,281 bytes, SHA-256
  `aa7fd9372205f5e092160f4aa05df1f54eb62474bd8d486f9058b6d99589861b`) and the Assignment 30 addendum (15,711 bytes,
  SHA-256 `c8a0e6c945774940edb6846a4e83e39832806ce599c8ba4ba76f5a8df193e82e`) are historical and preserved unmodified.
- **Cross-reference.** The adoption commit is recorded administratively in the `phase-4-gate-b-feasibility`
  register. Adoption releases nothing (D4-49K).

| ID | Decision |
|---|---|
| **D4-49A** | **Record.** Record the owner's policy directions OD-33-1 to OD-33-6, issued on Assignment 33 (Minimum Supervised Verification Path Assessment, 47,240 bytes, SHA-256 `f6e631177da41717573a058871d2f56f7c66becd65de7f0e42a668ab41ff0ceb`). AU-7 is unchanged. Assignment 29's verdict and dispositions (21 PASS, 3 FAIL: C12, C21, C22), the cumulative architectural nonconvergence and every historical disposition are preserved and not reset. |
| **D4-49B** | **Hosted formal execution is not AD2 (OD-33-1).** Formal Gate B execution of the frozen schedule on the disposable GitHub-hosted cells L16, L18, W16 and W18 (D4-37 AU-4) is domain **HF, hosted formal execution** (supplement B.2, Part C). It is not an AD2 operation. Neither the existing route nor the revised AD2 route governs it, and B.3–B.5 and B.7–B.13 do not apply to it as such; the execution-ownership and evidence-origin outcomes of B.4.5 items 1 and 3 apply to HF as Part C.5 states them, without persistent admission, medium, claim or coordination mechanics. Part C states its requirements. Part B is unchanged for every persistent operation: every applicable persistent host-executed, guest-executed or mixed operation, dispatch constituent, export and preservation remains in its domain under its existing safeguards, and attendance does not change a domain (B.2). Adopt supplement Revision 4 and Gate B Plan Revision 10. |
| **D4-49C** | **Hosted eligibility (OD-33-2).** Hosted formal execution does not depend on: "independently authorised persistent readiness" (Prerequisite 7); the persistent observations of Plan §10; persistent preparation; or the former DRP Increment 5 ordering. A formal case whose validity depends on a persistent observation is recorded NOT RUN. Prerequisites 1–5, Prerequisite 7 (other than persistent readiness), the Prerequisite 8 check of protected Windows application executable directories through privileged use (alone, on each hosted Windows cell), and Plan §7 per-case and per-cell eligibility apply unchanged at the exact formal commit. The rest of Prerequisite 8, including strict authenticated resource admission, the inventory at every storage transition and its preventive limits, applies in full to persistent operations. Hosted platform capacity and schedule fit are planned separately at readiness and are not Prerequisite 8 resource admission. |
| **D4-49D** | **Track P deferred; partial acceptance (OD-33-3).** The following are deferred and reported NOT RUN in Gate B: V-H(5) and (6); D-8; B-7 persistent reboot, interruption and restoration evidence; the Windows Proof 2 (g) real stalled copy. Windows (b) remains a labelled Java seam under OD-R5. AU-7 items remain NOT RUN. Gate B may be accepted in part (Plan §8.5). A partial acceptance names every item and cell that is not accepted, with its outcome, and the contract fail-closed route that remains in force. D-1 and D-3 remain conditional approvals. The OD-8 condition remains unverified. Persistent preparation and D4-37 AU-4 persistent VM use remain on HOLD. Any later persistent verification needs its own owner policy decision, governing amendment and separate release, including where it is performed within Gate C platform verification. A Gate C transition decision explicitly dispositions or excludes every affected unaccepted capability (package §2.3 G-2). |
| **D4-49E** | **Hosted V-H prerequisite (OD-33-4).** For each Proof 1 binding case on a hosted cell, the V-H prerequisite is V-H points (1)–(4) PASS on that cell, in the same execution, at the tested commit. This is an explicitly approved exemption under Plan §7, limited to that scope. V-H is never reported PASS on this basis. It is reported "V-H (1)–(4): [outcome]; V-H: NOT PASSED — (5), (6) NOT RUN". A binding case whose required observation depends on identifier stability across reboot, service restart, OS update or clone remains NOT RUN. |
| **D4-49F** | **One attended authorization per exact formal run (OD-33-5).** AU-9 is granted per run (Part C.3). Each formal run requires one attributable, attended owner authorization that binds: a unique run-authorization identity; the full executable commit SHA; the cells; and the exact schedule, items and cases, with no shakedown filter. Execution without such an authorization, and any replay, is refused **preventively** before the first proof effect. "Replay" means any repeated attempt of the released run, including a platform re-run or resume, and any reuse of its authorization, including where its consumption is uncertain. A genuinely new run, including one at the same commit, is not replay only if it carries its own distinct attended authorization, issued after any required Part C.4 classification of earlier attempts. Every prior attempt is preserved. The refusal mechanism is a design acceptance requirement (Part C.3), selected at Milestone 2. It may not depend on a paid GitHub feature, a locally restorable state or voluntary restraint. |
| **D4-49G** | **Evidence provenance and preservation.** Each run's SHA-256 manifest is anchored in the platform's server-retained run record as well as in the evidence artifact. Committed evidence is verified against both. Every attempt is preserved, including adverse, interrupted, invalid and refused attempts. Sanitized evidence is committed under AU-10 and preserved, verified, in a second independent location before the platform's artifact or log retention expires, each by a separately authorized step (Part C.6). Naming a destination grants no access or destructive authority; the hosted run has no access to owner storage, hosts or credentials. Evidence not produced under a matching valid run authorization, or whose actual legitimate producer, bound inputs and truthful completion are not established, is never formal evidence, whatever its digest agreement (B.6 applied by Part C.5). No formal evidence is deleted before the owner's Gate B disposition. |
| **D4-49H** | **Preserved.** Unchanged: the contract (Draft 8), INV-1 to INV-10 and A-1 to A-8; proof populations, schedules, required observations and acceptance criteria; outcome categories (Plan §4.6); F-R timing (D4-35); AU-6 identities; Plan §8.6 (no automatic redesign); and every fail-closed consequence of unverified behavior. Synthetic, shakedown or analytical material never substitutes for formal evidence. |
| **D4-49I** | **Development planning (OD-33-6).** On adoption, DRP Revision 2 (Assignment 34, as corrected under Assignment 36) replaces the Assignment 18 DRP and the Assignment 30 addendum as the controlling development planning artifact. The five-increment critical path is withdrawn. Increments 1–4, Alternative B and Revisions 1–3 of the Increment 1 design are historical, are not resumed, and their findings are preserved. D4-47G applies to the single hosted-readiness increment. Its focused implementation review, conducted at the exact formal commit, serves as the final integrated review before formal release. This supersedes D4-48J only for the statement that the Assignment 18 DRP remains controlling. |
| **D4-49J** | **Findings and registers (unchanged).** As D4-48K. E-1 to E-19 remain NOT VERIFIED and are allocated to Track P (none applies to Track H; package §4.1). E-20 remains proposed, unadopted and NOT VERIFIED. No finding is closed, removed or downgraded by this decision, and no readiness or qualification credit is given. |
| **D4-49K** | **Authority.** D4-49, proposed or adopted, authorizes none of the following: design, implementation, tests, empirical qualification, persistent activity, AU-9 execution, Gate B acceptance, Gate C, WP2 work or expenditure. Adoption requires a focused independent governing review, owner approval of the exact text and a documentation-only adoption. Each milestone activity requires its own owner release. |

**Holds after adoption:** as after D4-48. The DRP holds are replaced by DRP Revision 2. Persistent preparation:
HOLD. Gate B: NOT ACCEPTED. AU-9: NOT AUTHORIZED until a run authorization under Part C.3. Gate C: NOT AUTHORIZED.
WP2: HOLD. Expenditure: NOT AUTHORIZED.

---

## Approved decision (owner, 2026-12-23): D4-50 WP1 partial Gate B acceptance and restricted Gate C transition

**Status: APPROVED by the owner on 2026-12-23 (D4-46 Assignment 51).** This is an acceptance and transition decision
under the existing governing requirements (D4-49D, Plan Revision 10 §8.5, DRP Revision 2 Milestones 4 and 5). It is
not a governing amendment and changes no proof population, schedule, required observation or acceptance criterion.
It closes DRP Revision 2 Milestone 4 and opens Milestone 5 within the boundary of D4-50H only.

**Basis.** The owner accepted Assignment 50 as the completed independent formal results review (Plan §8.5):
`Gate-B-D4-46-Assignment-50-Consolidated-Independent-Formal-Results-Review.md` (17,896 bytes, SHA-256
`8403202146310d0fb25dd024e0a9f20a409c49fe5961d671a07e990f47a36ce5`), recommendation **PARTIAL GATE B ACCEPTANCE
RECOMMENDED — PRODUCT-DEVELOPMENT TRANSITION MAY BE CONSIDERED**. The owner adopted it as **PARTIAL GATE B
ACCEPTANCE — RESTRICTED PRODUCT-DEVELOPMENT TRANSITION APPROVED**. The review's findings and reasoning are the
reviewer's and are not restated here; that report controls their wording. Controlling development plan: DRP Revision
2 (13,463 bytes, SHA-256 `e1f0e206e31fa9fcdfaa675e0715bdd1207fe0ed9149f2407448c96f71eaeb32`; D4-49I).

**Accepted evidence identities** (branch `phase-4-gate-b-feasibility`; these exact identities only):

| Item | Identity |
|---|---|
| Governing commit | `0b714dc69501f1fe014ce87c2e9f6ff6f647bd3a` |
| Executable (E7) | `27222face66ba8d28406c6e076f1b55db163ea8e` |
| Release commit (RA-20261223-01) | `69b3a02763f0c6ec353274af0d9ad3bbb25d4990` |
| Retirement commit | `a70607dd904b0d374a3d4cc066b251710f9de28a` |
| Formal run | GitHub Actions run `51378048704`, attempt `1`; L16 job 158741461828 (interrupted), L18 job 158741461930, W16 job 158741461936, W18 job 158741461752 |
| Evidence commit (AU-10) | `c052bce8ecbedc108dd6553984ecc808bacc3cb7`, tree `93245acd972b722868e95f479359f9cda8452939`, `test-evidence/gate-b/RA-20261223-01/` |
| Scope / partition | SHA-256 `1083f8bf58d4556f371f48e109e1b966d781c2043794a68a953f6027949cc2f7` / `b8d5635e8f478596613d053efc1bdc1fcc35a4b9962d0e70365bca67ca2fb3f2` |
| Evidence manifests | `MANIFEST-A48.sha256` (31,504 bytes, SHA-256 `d460b757ef42fba29defbf71ac65a389204b76e8407096447b1acace58a856ee`); `MANIFEST-ARCHIVE.sha256` (35,161 bytes, SHA-256 `781fde4b01ef7087e38bbab84e3d30a27001bbf1e78864360e89b6d938e6a470`) |
| Results record | `docs/PHASE-4-WP1-GATE-B-RESULTS.md` at the evidence commit (10,517 bytes, SHA-256 `b7de8c86575d53c5813f25454f1109f1495bb6c3d1726087a3a5329025a5c771`) |

| ID | Decision |
|---|---|
| **D4-50A** | **Partial Gate B acceptance (G-1, first part).** Gate B is accepted **in part**: exactly the cell-local observations in the matrix below, at E7, run 51378048704 attempt 1 and evidence tree `93245acd…`, each with its stated limit, exclusion and required refusal. Nothing beyond a stated credit is accepted. **Complete Gate B acceptance is not declared.** No four-cell pass, production behavior or prototype transfer follows. Recounted CASE records (PASS / diagnostic FAIL / INVALID / NOT RUN): L18 94/1/0/8, W16 50/1/1/46, W18 49/1/2/46; L16 none. These are records, not validating tests, and summaries and positive diagnostic records add no proof credit. |
| **D4-50B** | **Unaccepted populations and fail-closed routes (G-2, first part).** Every population not credited in D4-50A is unaccepted, and the contract fail-closed route in the matrix's final column, together with every other governing conservative route, remains in force until verified. In particular: **L16** has no credit (interrupted under Part C.4; preserved, never resumed); L16 coverage is unestablished and L18 is no substitute. **Windows P1** is not passed on W16 or W18 (P1(5) INVALID, harness lifecycle conflict); on each, its 28 dependent local records (6 F-O, 18 Proof 2, 3 §12.1, 1 F-R) remain NOT RUN; unproved E-1 means automatic reclaim is refused and administrative resolution is required. **W18 Proof 1(g)** is INVALID (harness target identification); no product restart failure is established. **V-H** is not accepted as a complete proof anywhere: (1)–(4) is a hosted prerequisite only (D4-49E); (5)–(6) NOT RUN; no assumed stable identity. **P3** and all AU-7 items: NOT RUN; conflicting takeover is refused pending verified storage or access resolution. Proof 1 NAS and Proof 2 (b)/(g) NFS: NOT RUN; no extension to SMB or other storage. The diagnostic Java comparator results (L18 case 5; Windows comparisons 1–3) preclude reliance on that fallback. Remote PostgreSQL and other untested configurations gain no credit. |
| **D4-50C** | **G-1: restricted Gate C.** Restricted WP1 Gate C product-engineering work on `phase-4` is approved, beginning on the basis of this partial acceptance, within the boundary of D4-50H. Gate C requires its own written review plan (EDI §10A.1) before its first independent implementation review. |
| **D4-50D** | **G-2: conservative routes and deferred verification.** Every unaccepted population, conservative route and fail-closed behavior identified by Assignment 50 is preserved. Product work keeps unproved paths disabled and relies on none of: L16 parity; Windows automatic reclaim; uncaptured former-writer effects; unrestricted maintenance; reboot, restart, update or clone identity continuity; unattended restoration or service re-enable; production throughput. OD-3 (FileChannel) and OD-6 (dedicated non-superuser) feasibility extends only to the cells and boundaries tested; no substitute dependency and no additional privilege. Additional hosted and persistent verification is **deferred until an actual development requirement makes it necessary**; any such verification needs its own decision and release (persistent verification also needs the D4-49D policy decision and governing amendment), with a fresh attended Part C.3 authorization for any hosted run. |
| **D4-50E** | **G-3: reuse.** Gate C reuses accepted requirements, demonstrated mechanisms, observed limitations and regression scenarios. Prototype, runner and assurance code on `phase-4-gate-b-feasibility` is **not** transferred into the product automatically (Plan §4.2, §11.2); any reuse of such code is a separate, explicit owner decision with its own review. The feasibility branch is not merged into `phase-4`. |
| **D4-50F** | **G-4: open decisions at their boundaries.** OD-4 (runtime mismatch lifecycle) before implementation of the affected startup and mismatch behavior; OD-1 (D-LP-9 (a)) before the applicable ordinary-order implementation and acceptance; OD-2 (D-LP-3) before retry and closure implementation; OD-5 (receipt representation) before DDL. Each is decided at its applicable implementation boundary. No decision is introduced through an implementation assumption; work that would cross an undecided boundary stops. OD-8 remains unverified (D4-49D). |
| **D4-50G** | **Continued deferrals, nonacceptance and retained obligations.** Track P (V-H (5)–(6); D-8; B-7; the Windows Proof 2 (g) real stalled copy) and every AU-7 obligation remain deferred and NOT RUN. D-1 and D-3 remain conditional approvals. D1 remains NOT ACCEPTED and Alternative B remains not adopted (D4-48). Assignment 29's verdict and dispositions, the cumulative architectural nonconvergence and every historical finding stand (D4-49J); no finding is closed by this decision. E-1 to E-19 remain NOT VERIFIED; E-20 remains proposed, unadopted and NOT VERIFIED. The Plan §3.2 retained obligations are Gate C work and are not satisfied by any Gate B result: the complete EDT, operation-row-writer and implicit-lock inventory and all retained-window reorderings; codebase-wide outermost T-1, T-4 and T-6; §5.8 effect-inventory completeness; the full privilege inventory and deployment changes; realistic inherited-state fixtures; B-9 current-run revalidation and the late-runner test; §5.8 integrity and recovery compatibility; the full Phase 0–4 regression matrix on Windows and Linux × PostgreSQL 16 and 18; realistic renewal load; verification of any further storage topology. All formal evidence and both preservation copies are kept. |
| **D4-50H** | **Initial Gate C authorization boundary.** Authorized now: source-derived product inventories and analysis on `phase-4`; identification of the first bounded implementation increment; its §10A.1 review plan; identification of the owner decisions it needs. **Not authorized:** product runtime implementation, DDL, executable or test modifications, which each require the applicable owner decisions and a subsequent bounded implementation release; any formal Gate B execution, harness correction, persistent preparation, empirical qualification or prototype transfer; production use, deployment, unrestricted maintenance behavior or reliance on unproved recovery or identity continuity; Gate C acceptance; WP2 work (HOLD); any expenditure. |

**Holds after this decision:** Gate B: PARTIALLY ACCEPTED (D4-50A only); complete Gate B NOT ACCEPTED. Gate C:
RESTRICTED — preparation within D4-50H only; implementation release NOT GRANTED; Gate C NOT ACCEPTED. AU-9: NOT
AUTHORIZED. Persistent preparation and Track P: HOLD (D4-49D). WP2: HOLD. Expenditure: NOT AUTHORIZED.

**Partial-acceptance matrix (Assignment 50, transcribed exactly).** Each entry names the maximum recommended
**cell-local** credit at this exact E7/run. U means unestablished after interruption. NR means recorded NOT RUN. I
means invalid. D denotes a diagnostic. Exclusions are outside that cell's population. Withhold anything beyond the
stated credit. The final column applies equally to U on L16 wherever applicable.

|Item|L16|L18|W16|W18|Limit or required refusal|
|---|---|---|---|---|---|
|Prerequisite 8|Linux excluded|Linux excluded|Pass|Pass|Run-specific Windows admission only. Without protected paths stop dependent use.|
|V-H|U|1,3,4. 2 excluded|1–4|1–4|Hosted prerequisite only. 5–6 NR everywhere. No full PASS, assumed stable identity or substitute file. Refuse uncertain binding.|
|V-R|U|1–5,N|1–5,N|1–5,N|Only demonstrated role grants. No escalation, broader signalling or unverified administrative action.|
|P1|U|Native 1–8|1–4,6–8. 5 I|1–4,6–8. 5 I|No Windows P1 pass. Unproved E-1 means refuse automatic reclaim and require administrative resolution.|
|P2|U|1–9|1–9|1–9|5 is a control. Enforce single-channel restrictions. Missing or uncertain fence blocks maintenance. No automatic JNA.|
|F-T|U|All 3|All 3|All 3|Only tested T-1/4/6 paths. Refuse nested or uncertain ownership.|
|F-O|U|Six paths/schedules|6 NR|6 NR|No reliance on unproved O-first paths. Stop or roll back on uncertainty, no ad hoc lock strengthening.|
|Proof 1|U|a–o, three extra e probes, 12 Linux installer observations|a–o and three extra e probes|Same except g I|NAS NR. Linux installer cases excluded on Windows. No unproved exclusion, migration, rebind or restart. Keep offline if exclusion or recovery is uncertain.|
|Proof 2|U|Local a–q plus p identity probe|18 local NR|18 local NR|Windows placement control excluded on Linux. No ambiguous takeover, stale effect or cleanup. Leave pending until exit and settlement established.|
|§12.1|U|A and B. C descriptive only|3 NR|3 NR|No reliance on unproved survivor interaction. Busy row refuses, retry fresh. No multi-row renewal.|
|F-R|U|Acceptance load only|NR|NR|No general throughput claim or rebatching. Expiry alone cannot permit physical cleanup.|
|P3|U for hosted evidence|NR|NR|NR|AU-7 everywhere including L16. Refuse conflicting takeover pending verified storage/access resolution.|

**Cross-reference.** This decision is recorded administratively in the `phase-4-gate-b-feasibility` register. That
branch is not merged.

---

## Owner acceptance (2026-12-23, D4-46 Assignment 54): Gate C increment C1, and the C2 release

**C1 acceptance.** The owner accepted Assignment 53 as the completed independent C1 implementation review and
accepted **Increment C1, components A–D** (outermost-transaction guard; single-row receiver lease renewal; guarded
stale-receiving abandonment; guarded request-only cancellation), **at exactly the reviewed commit**:

| Item | Identity |
|---|---|
| Accepted C1 commit (`phase-4`) | `023bf55e184bab441ac9a512944f9d5e79768fe2` (parent `408646c`) |
| Implementation record (Assignment 52) | `Gate-C-D4-46-Assignment-52-C1-Implementation-and-Regression-Record.md` (15,732 bytes, SHA-256 `ae4161a053f84757c2b5b7a3cc9381124a3eaa77c23d65984ed241af1939ea16`) |
| Independent review (Assignment 53) | `Gate-C-D4-46-Assignment-53-Independent-C1-Implementation-Review.md` (10,991 bytes, SHA-256 `67830d783d082a7d460893b92bdc635fac1232b06f432ca5d9cc76d99fe4fb5a`) |
| CI regression at the accepted commit | run `51481138741`, attempt 1: four cells, 851 tests each (426 unit + 425 integration), 0 failures |
| Engineering record (Assignment 51) | `Gate-C-D4-46-Assignment-51-Initiation-and-First-Increment-Engineering-Record.md` (33,656 bytes, SHA-256 `d850feaf47237adacbc0ced070c889f9c12e74215938dc3128301580f4904066`) |

- Acceptance covers that exact scope only. It is not Gate C, WP1 or complete Gate B acceptance, and no production
  capacity, operating envelope or throughput follows from it.
- **Finding 53-01** is retained as **MINOR and nonblocking**, with closure at the **Gate C realistic renewal-load
  assessment**. Its independent wording is transcribed verbatim in `PHASE-4-GATE-C-CORRECTIONS.md`. The renewal
  interval does **not** guarantee a fixed number of successful renewal passes per receiving timeout, and nothing
  here establishes production capacity.
- The retained Gate C obligations of D4-50G and Assignment 52 §6 are unchanged except as C2 addresses B-9.

**C2 release.** The same assignment authorized bounded product implementation of Increment C2: Architecture C
contract §4.3, B-9 grouping current-run revalidation and the associated late-runner regression, from the accepted
C1 commit, with no separate design checkpoint, no DDL, dependency, privilege or installer change. Its written review
plan (EDI §10A.1) is the Assignment 54 commission §7: one consolidated independent implementation review. C2's
acceptance is the owner's and is not made contingent on, or implied by, this C1 record.

**Holds after this entry:** C1 ACCEPTED (exact scope). C2: released, NOT ACCEPTED. Gate C: NOT ACCEPTED. Gate B:
PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. Expenditure: NOT AUTHORIZED. All D4-50B and
D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-25, D4-46 Assignment 58): Gate C increment C2, OD-1, and the C3 release

**C2 acceptance.** The owner accepted Assignment 57 as the completed focused independent reverification of finding
55-01, closed **55-01**, and accepted **corrected Increment C2** (Architecture C contract s.4.3 B-9 grouping
current-run revalidation, with the 55-01 startup-authority correction) within its independently reviewed scope,
**at exactly the reviewed executable**:

| Item | Identity |
|---|---|
| Accepted C2 executable (`phase-4`) | `11d516cb8644ca5e349ff7fae8289c8c08bf23c0` (parent `cbd9c2e`, the reviewed C2 commit) |
| Implementation record (Assignment 54) | `Gate-C-D4-46-Assignment-54-C1-Acceptance-and-C2-Implementation-Record.md` (16,175 bytes, SHA-256 `dedff086e0b0017f220284107faf08ffe2659b87de0b8dd2effaae97cda19714`) |
| Independent review (Assignment 55) | `Gate-C-D4-46-Assignment-55-Independent-C2-Implementation-Review.md` (11,108 bytes, SHA-256 `b44c4375260e83ace8f1a19431c63a64c257fec960ac7097fbb870a1471338d0`) |
| Correction record (Assignment 56) | `Gate-C-D4-46-Assignment-56-C2-Startup-Authority-Correction-and-Regression-Record.md` (17,790 bytes, SHA-256 `7f44abd67391ed83248ccda0d9519993769425abd16cba8086fee5805e2d1406`) |
| Focused reverification (Assignment 57) | `Gate-C-D4-46-Assignment-57-Focused-Independent-55-01-Reverification.md` (10,051 bytes, SHA-256 `07e17be5c8f01bc67ef5c3214d36380e48e516604871751c181806382250ba1a`): **ACCEPT — READY FOR OWNER C2 ACCEPTANCE CONSIDERATION** |
| CI regression at the accepted executable | run `51527284911`, attempt 1: four cells, 861 tests each (426 unit + 435 integration), 0 failures |

- Acceptance covers that exact scope only. It is not Gate C, WP1 or complete Gate B acceptance. Assignment 57's
  stated limits are retained: its connection and transaction conclusion depends on the reviewed common DataSource
  wiring, and the Assignment 56 cleanup claim is narrower than written (abort and close fallbacks do not by
  themselves prove physical pool eviction for every unusual driver failure).
- **C1** remains ACCEPTED at `023bf55` (exact scope). Finding **53-01** remains OPEN, MINOR and nonblocking, with its
  closure and its renewal-load verification obligation at the Gate C realistic renewal-load assessment, unchanged.

**OD-1 adopted.** The owner adopted **D-LP-9 (a)**, administrator coordination, as specified in the lock-protocol
proposal s.4.10 with the LP-14b acceptance population and its amendments (the fourth assessment s.8 gate items 1–8),
for resolution of **GAS-P4-003**. This decides OD-1 only. OD-2 to OD-8 and every existing deferral are unchanged.
GAS-P4-003 remains OPEN until the C3 implementation is independently reviewed and the owner disposes of it.

**C3 release.** The same assignment authorized bounded product implementation of **Increment C3**: the existing
D-LP-9 (a) specification (reserved two-int4 key `pg_advisory_xact_lock(7340, 1)`; outermost-transaction enforcement
and acquisition first; explicit READ COMMITTED; fresh nonlocking read of the enabled administrators after the key;
last-enabled-administrator invariant; unchanged authorization, validation precedence, optimistic concurrency,
account behavior and history attribution; the documented insert-only exception for account creation and CLI
`create-admin`; removal of the administrator-row FOR UPDATE), with its tests, publication on `phase-4` and existing
ordinary CI. No schema, privilege, dependency or infrastructure change. Its review plan (EDI s.10A.1) is the
Assignment 58 commission s.7: one consolidated independent C3 implementation review; focused reverification only of
corrected defects and their direct dependencies.

**Holds after this entry:** C1 ACCEPTED (exact scope). C2 ACCEPTED (exact scope, `11d516c`). C3: released, NOT
ACCEPTED. Gate C: NOT ACCEPTED. WP1: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED.
WP2: HOLD. Expenditure: NOT AUTHORIZED. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-25, D4-46 Assignment 60): Gate C increment C3 and closure of GAS-P4-003

**C3 acceptance.** The owner accepted Assignment 59 as the completed consolidated independent C3 implementation review,
closed finding **59-01**, accepted **Increment C3** (D-LP-9 (a) administrator coordination, OD-1) and closed
**GAS-P4-003**, each within the independently reviewed scope and **at exactly the reviewed executable**:

| Item | Identity |
|---|---|
| Accepted C3 executable (`phase-4`) | `edca50fe98efd734fb63f52ce051f84028f15ee0` (parent `3b6cf0b`) |
| Implementation record (Assignment 58) | `Gate-C-D4-46-Assignment-58-C2-Acceptance-and-C3-Implementation-Record.md` (18,304 bytes, SHA-256 `efa8a9cc8a8815ec8c4b5c6e4c742bccb6b558fbd84ee47a7c1675165f7c3ccb`) |
| Independent review (Assignment 59) | `Gate-C-D4-46-Assignment-59-Consolidated-Independent-C3-Implementation-Review.md` (10,765 bytes, SHA-256 `f7ce55a202df58c579cc947934884a09111c1fd70ff45167e929c6c059c660dc`): **OWNER DISPOSITION REQUIRED**, no material product defect |
| CI regression at the accepted executable | run `51751342515`, attempt 1: four cells, 874 tests each (426 unit + 448 integration), 0 failures |

**Specific evidence substitution (59-01).** For this gate only, the owner accepts the controlled reproduction of the
old deadlock and the corrected service-level evidence in place of the original application-service reproduction and
replay requirement (fourth assessment s.8 items 1 and 2; LP-14a).
- **The original end-to-end requirement was not executed**, and no record may represent it as executed.
- What was shown: the old cycle, with the removed SQL verbatim, at database level (one 40P01); and the corrected
  `UserService.update` against the same controlled history transactions, all completing.
- The substitution is not a precedent for any other gate, and it gives no additional empirical or Gate B credit.

**Unchanged.** C1 remains ACCEPTED at `023bf55` and C2 at `11d516c`, each in its exact scope. Finding **53-01** remains
OPEN, MINOR and nonblocking, with its closure and renewal-load obligation at the Gate C realistic renewal-load
assessment. OD-2 to OD-8 and every deferral are unchanged.

**Holds after this entry:** C1, C2 and C3 ACCEPTED (exact scopes). No further increment is released. Gate C: NOT
ACCEPTED. WP1: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. Expenditure:
NOT AUTHORIZED. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Adopted decision (owner, 2026-12-25): D4-51 WP1 Gate C development and activation boundary

**Adoption.** Under D4-46 Assignment 61 the owner accepted Assignment 60 as completed work and adopted D4-51 **exactly
as drafted** in its record section 4: `Gate-C-D4-46-Assignment-60-C3-Acceptance-and-Remaining-Development-Boundary-Record.md`
(20,281 bytes, SHA-256 `8db81db9940e607826b7efd82596f6b3a58595ac6818558a1cdfd375047b1b24`). No separate governing review
is commissioned: the consolidated independent C4 review also verifies the fidelity of this text and C4's compliance
with its isolation requirements. The contract text is not edited. The adopted text, transcribed exactly:

> **D4-51 WP1 Gate C development and activation boundary**
>
> **D4-51A Terms.** *Development* is writing product source, development-only schema and tests, and running them only
> against disposable databases and disposable storage. *Activation* is any use of a mechanism with a non-disposable
> archive, its installation or deployment for such use, or any reliance on it as qualified.
>
> **D4-51B Verification conditions.** Where the contract (§10.1, §13), D4-34, D4-49 or D4-50 requires a selected
> mechanism to be verified before implementation, that verification is required before **activation**. It is not
> required before development under a bounded owner release. This applies to OD-3, OD-6 and OD-8 as selected by D4-34,
> and to the unaccepted populations of D4-50B.
>
> **D4-51C Choices.** OD-2, OD-4, OD-5 and the exact OD-6 product grants remain to be decided by the owner before the
> affected behavior is implemented. OD-5's gate "before DDL" applies to receipt DDL and to every migration in the
> product corpus. It does not apply to development-only schema that contains no receipt.
>
> **D4-51D Isolation.** Each release under this decision states how the mechanism is kept from activation. The means
> must be structural, must fail closed and must be tested. A configuration setting alone is not sufficient. Test host
> identities are synthetic, exist only in tests, and are never a product source or fallback.
>
> **D4-51E Unchanged.** All safety invariants, exact host and process identity requirements, fail-closed routes and
> empirical obligations stand. Restrictions on automatic reclaim, maintenance, migration and production operation
> stand. Development results give no Gate B, V-H, P1 or platform-qualification credit.
>
> **D4-51F Activation.** Activation requires a separate owner decision naming the mechanism, the platforms and cells,
> and the verification relied on. This decision releases no increment, migration, proof execution, deployment or
> expenditure.

### C4 release (owner, 2026-12-25, D4-46 Assignment 61)

The same assignment releases bounded **Increment C4**, the durable operation-ownership core, as specified in the
Assignment 60 record section 5, from `phase-4` `99609bb7d0590a67199edd185a1ba22b8714ed16` (accepted C3 executable
`edca50fe98efd734fb63f52ce051f84028f15ee0`), and approves its section 6 review plan (EDI s.10A.1): one consolidated
independent review, then focused reverification only of corrected defects and their direct dependencies.

- **Released:** the complete six-field token and strict identity validation; T-1 acquisition, including the inserting
  form; T-4 exact-token release; T-2 unknown-outcome resolution; the T-3 and T-5 complete operation-row prefix; the
  operation level of `LockSequence`; the development-only test schema and tests; publication on `phase-4`; existing
  ordinary CI.
- **Isolation (D4-51D):** C4 is development-only. It has no product migration, operational caller, application wiring,
  activating configuration switch, product source of a host identity, or receipt schema, and it changes no existing
  effect window. The AHEAD schema state alone is not relied on as the isolation boundary.
- **Not released:** automatic reclaim (any existing token owned by someone else is refused), product migration,
  operational wiring, prototype transfer, formal Gate B execution, persistent preparation, empirical qualification,
  deployment, activation, or expenditure.
- **Undecided or outstanding:** OD-2, OD-4, OD-5 and the exact OD-6 product grants are undecided. OD-8 verification is
  outstanding. No Gate B, V-H, P1 or platform-qualification credit is given.

**Holds after this entry:** C1, C2 and C3 ACCEPTED (exact scopes). C4: released, NOT ACCEPTED. Gate C: NOT ACCEPTED.
WP1: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. Expenditure: NOT
AUTHORIZED. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-25, D4-46 Assignment 65): Gate C increment C4, OD-4, OD-5, and the C5 release

**C4 acceptance.** The owner accepted Assignment 64 as the completed independent reverification, closed findings
**62-01** and **62-02**, and accepted **corrected Increment C4** (durable operation-ownership core) within its
independently reviewed **isolated development scope** under D4-51, **at exactly the reviewed executable**:

| Item | Identity |
|---|---|
| Accepted C4 executable (`phase-4`) | `9c05a159b2109766a041c4a5b341d57718c697c1` (parent `718eea8`, the reviewed C4 commit) |
| Implementation record (Assignment 61) | `Gate-C-D4-46-Assignment-61-D4-51-Adoption-and-C4-Implementation-and-Regression-Record.md` (14,749 bytes, SHA-256 `ea701ee61a603d0d5efdde98f4a077157f16b2dbb179bbf4a026b6515f2a4281`) |
| Independent review (Assignment 62) | `Gate-C-D4-46-Assignment-62-Consolidated-Independent-C4-Implementation-Review.md` (11,202 bytes, SHA-256 `d6cf0528a0fa9aa63382f6d863d28e2423e945d1253fecfd8ab0380228eaebae`) |
| Correction record (Assignment 63) | `Gate-C-D4-46-Assignment-63-C4-Ownership-and-Settlement-Correction-and-Regression-Record.md` (10,108 bytes, SHA-256 `8e65a80dc85fc9ba190cc13c28a0f88be87585ed7b5aa6eeecfc71eb5277e5f5`) |
| Focused reverification (Assignment 64) | `Gate-C-D4-46-Assignment-64-Focused-Independent-C4-Reverification.md` (10,217 bytes, SHA-256 `6a0756bc7c3d707873bffff8144bb44f7a69a8629f5b9ce372cb371c6844967a`): **ACCEPT — READY FOR OWNER C4 ACCEPTANCE CONSIDERATION** |
| CI regression at the accepted executable | run `51889671398`, attempt 1: four cells, 969 tests each (464 unit + 505 integration), 0 failures |

- Acceptance does **not** authorize activation and establishes no platform qualification.
- **Retained before any window conversion or operational reliance** (Assignments 62 and 64): handling of a definite
  COMMIT rejection; common DataSource and owner-thread discipline; complete operation discovery; final lock strengths;
  filesystem completion; and qualification of pool cleanup and real network failure during settlement. The warning
  "backend still present" on an undecided result is not affirmative evidence of presence.

**OD-4 adopted.** On a runtime identity mismatch detected after startup: **latch and controlled exit**, as recommended
in contract s.10.3. No new interval starts; open intervals reach T-4 or stop at a checkpoint keeping their tokens; then
the process exits. No effect runs under the wrong identity, and the fence is not released while effects remain.

**OD-5 adopted.** Maintenance receipts are kept in a **dedicated append-only table**, as recommended in contract s.9 and
s.13, under the data contract of s.9.2.

The contract text is not edited; its s.13 table still lists both as open. This entry is the record of the decisions.

**C5 release.** The same assignment releases bounded **Increment C5**, control schema and installation identity, for
isolated development under D4-51, from `phase-4` `dafdaefcb6a6626ac7c721465090373c89887431`:
- **Released:** a candidate control migration following V0001–V0025 (`installation_state`, the six token columns, the
  receipt table and the atomic OFFLINE and SEED initialization), tested only on disposable databases and kept outside the
  product migration corpus; the OD-8 host-identifier reader; capture of the own native process identity; the OD-3
  FileChannel fence; the s.10.3 admission predicates; the OD-4 latch and controlled-exit coordination; tests;
  publication on `phase-4`; existing ordinary CI.
- **Isolation (D4-51D):** structural and tested. No product migration, entry path, wiring or setting reaches any of it,
  no unqualified identity or fence confers operational authority, and no existing preservation window is converted.
- **Review plan (EDI s.10A.1):** the Assignment 65 commission s.9: one consolidated independent C5 implementation review;
  then focused reverification only of corrected defects and their direct dependencies.
- **Not released:** operational migration or wiring, activation, reclaim, observation of former owners, role or privilege
  deployment changes, formal Gate B execution, persistent preparation, empirical qualification, prototype transfer or
  incremental expenditure.

**Undecided or outstanding:** OD-2 and the exact OD-6 product grants are undecided. OD-8 verification is outstanding. No
additional Gate B, V-H, P1, P2 or empirical qualification credit is given.

**Holds after this entry:** C1, C2, C3 and C4 ACCEPTED (exact scopes). C5: released, NOT ACCEPTED. Gate C: NOT ACCEPTED.
WP1: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. Expenditure: NOT
AUTHORIZED. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner disposition (2026-12-26, D4-46 Assignment 69): OD-4 governing supplement, 66-02 closed, 66-01 open

The owner accepted Assignment 68 as the completed independent reverification
(`Gate-C-D4-46-Assignment-68-Focused-Independent-C5-Reverification.md`, 9,042 bytes, SHA-256
`cf82379fd9b660ae4b3fc8f12ab67cea8575182ff93662bc9944f4ecefe14423`) of corrected C5
`66674efb021915a797af4630d1529fa573ec3a06`.

- **66-02: CLOSED** on its independently established technical resolution.
- **66-01: OPEN and blocking.** This supplement is a policy disposition. The Assignment 68 finding, that a COMMIT could
  still be physically submitted after a recorded mismatch, is **not** represented as technically disproved. It was
  correct against the requirement then in force.

**OD-4 governing supplement, adopted by the owner.** It supplements the OD-4 adoption of 2026-12-25 above. The contract
text is not edited. The adopted text, transcribed exactly:

> **A. Final commitment authorization.** For an already legitimately admitted effect-bearing transaction, the final
> commitment authorization may be defined at an application decision serialized with identity-mismatch latching.
>
> **B. Scope of authorization.** The authorization applies to one exact transaction, on its established database
> connection, after completion of its authorized business work. It is nontransferable and does not authorize further
> business statements, effects, transaction retries or new intervals.
>
> **C. Mismatch first.** If the identity-mismatch latch wins the ordering, final commitment authorization is refused and
> the pending transaction must roll back.
>
> **D. Authorization first.** If final commitment authorization wins the ordering, the specific authorized COMMIT may be
> submitted and settled even if a mismatch is subsequently recorded. Physical submission need not precede the subsequent
> mismatch.
>
> **E. Continuing refusal.** An established mismatch remains sticky and prevents all subsequent business authorization.
> Mismatch recognition must not be postponed behind a database operation, commitment response, connection termination or
> unrelated lock wait.
>
> **F. Identity validity.** Final commitment authorization does not excuse operation against an already-known incorrect
> identity, an unestablished original authorization or a demonstrated violation of existing binding requirements.
>
> **G. Settlement.** Preserve truthful commitment classification, registration, ownership-token handling and the
> installation fence through settlement or safe withdrawal. Unknown outcomes receive the existing conservative treatment.
>
> **H. Cancellation.** Connection termination may be used for cleanup, but it is not required to enforce the
> commitment-authorization boundary.
>
> **I. Scope limitation.** This supplement changes the previous requirement concerning preventing physical COMMIT
> submission after mismatch. All other OD-4 protections, identity requirements, fail-closed behavior, qualification
> obligations and activation restrictions remain unchanged.

**Explicit consequences.** A previously authorized transaction may commit after a later mismatch. Multiple independently
authorized transactions may be outstanding concurrently.

**Released by the same assignment:** only the implementation correction needed for this boundary, its tests and records,
publication on `phase-4`, and existing ordinary CI, under D4-51 isolation. **Review plan (EDI s.10A.1):** the Assignment 69
commission s.8: one focused independent review of the supplement's faithful implementation, commitment authorization,
retained safeguards and affected regressions; the supported C5 schema, identity, fence and isolation determinations are
not reopened. No further speculative correction cycle is authorized; a blocker that needs broader redesign goes to the
owner.

**Not released:** product migration, operational wiring, automatic reclaim, formal Gate B execution, persistent
preparation, empirical qualification, activation or incremental expenditure.

**Holds after this entry:** C1, C2, C3 and C4 ACCEPTED (exact scopes). C5: NOT ACCEPTED. Gate C: NOT ACCEPTED. WP1: NOT
ACCEPTED. Gate B: PARTIALLY ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-037: OPEN. Expenditure: NOT
AUTHORIZED. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-26, D4-46 Assignment 73): Gate C increment C5, 66-01 closed, OD-2, and the C6 release

The owner accepted Assignment 72 and its verdict: `Gate-C-D4-46-Assignment-72-Focused-Independent-Connection-Containment-Confirmation.md` (8,978 bytes, SHA-256
`4e08b74adf0f36f5c647aef960b5bfeaeaab58e66f94850c63bcb5cd7e9071a9`).

- **C5: ACCEPTED** at exactly `3ec19aba4069ae7dd6d74bd192e70e588b4518ee`, within its isolated development scope under
  D4-51. No further C5 correction or review cycle is authorized.
- **66-01: CLOSED** under OD-4 as supplemented (Assignment 69) and the containment correction (Assignment 71).
- **66-02: remains CLOSED.**

**Evidence and its limits (Assignment 72).** CI run `51937018045`: 1,208 tests in each of four cells. The per-cell counts
rest on the verified comparison, because raw job-log transfers failed for the reviewer. The driver failures are
synthetic; no live PostgreSQL fault is qualified. Removing only the explicit contamination report survives the tests,
because an independent check also contains the connection. Neither eviction nor quarantine proves that a backend ended.

**Still structurally isolated.** Acceptance is not activation, operational wiring, product migration or qualification.
Everything outstanding stays required: the C4 and Assignment 70 conversion conditions; the exact OD-6 grants; OD-8
verification; settlement, network and platform obligations; maintenance and starting-version safeguards.

**Recorded separately, both OPEN (`issues.md`), and required before the affected paths are operationally accepted:**
GAS-P4-038 (an ordinary Spring transaction can commit after a failed rollback) and GAS-P4-039 (an advisory lock whose
acquisition is uncertain). Neither reopens C5 or an earlier acceptance.

**C6 released:** the retained records-domain lock ordering of contract s.4.1 and GAS-P4-002, as bounded by the
Assignment 73 commission, with one consolidated independent review.

**Two owner decisions during C6 (2026-12-26, answers to the builder's questions):**

- **OD-2 adopted for File correction: D-LP-3 as specified** in lock-protocol proposal s.4.6. Restricting a File locks it
  and its derivatives in UUID order. If derivatives keep being added, it tries three times, changes nothing and reports
  the specified Conflict. Administrator retry and closure under the ownership interval are not decided by this.
- **D-LP-6a and D-LP-6b included in C6, as lock order only:** `destroyHolding` locks both Files before the content, and
  `commitShared` locks the parent File before the content. This is not preservation-window conversion: tokens and the
  operation-row prefix stay deferred.

**Not released:** product control-schema migration, wiring or activation of C4 or C5, automatic reclaim, formal Gate B
execution, persistent preparation, empirical qualification or expenditure.

**Holds after this entry:** C1 to C5 ACCEPTED (exact scopes). C6, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY
ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-037: OPEN. All D4-50B and D4-50D fail-closed routes
remain in force.

---

## Owner acceptance (2026-12-26, D4-46 Assignment 75): Gate C increment C6, GAS-P4-002 closed, and the C7 release

The owner accepted Assignment 74 and its verdict: `Gate-C-D4-46-Assignment-74-Consolidated-Independent-C6-Implementation-Review.md` (11,095 bytes, SHA-256
`8ffad4d52e037a9daa1d2db5fec596949fec1a56e4fda111ea571e8a5c0d122c`).

- **C6: ACCEPTED** at exactly `9a07c5cbf10e118d0cc416ba8f4327f414b808d2`, within its released records-domain scope. No
  further C6 review is required.
- **GAS-P4-002: CLOSED** within that scope. This claims neither general WP1 deadlock freedom nor completed
  preservation-window work.
- **OD-2: satisfied** for File correction (D-LP-3). **D-LP-6a and D-LP-6b: satisfied** as lock order.

**Evidence and its limits (Assignment 74).** CI run `52003325675`: 1,233 tests in each of four cells. The totals rest on
the hash-verified comparison and the run status, because raw job-log transfers failed for the reviewer. The deadlock
controls are historical SQL statement orders; the uncorrected services were not run. The three-party schedule of D-LP-6b
has no separate SQL reproduction. The lock guard sees announced requests only, not implicit foreign-key, index or trigger
locks. No bound on waiting time is established.

**Still outstanding:** the operation-row prefix, tokens and conversion of the preservation windows; the C4 and
Assignment 70 conversion conditions; the exact OD-6 grants; OD-8 verification; settlement, network, platform and
activation qualification; the remaining WP1 lock-ordering obligations.

**C7 released:** GAS-P4-038 and GAS-P4-039 together, as bounded by the Assignment 75 commission, with one consolidated
independent review. The owner continues to accept loss of pool capacity or a controlled process shutdown in preference to
unsafe reuse of a connection.

**Not released:** product control-schema migration, preservation-window conversion, wiring or activation of C4 or C5,
automatic reclaim, formal Gate B execution, persistent preparation, empirical qualification or expenditure.

**Holds after this entry:** C1 to C6 ACCEPTED (exact scopes). C7, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY
ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-037, GAS-P4-038 and GAS-P4-039: OPEN. All D4-50B and
D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-26, D4-46 Assignment 77): Gate C increment C7, GAS-P4-038 and GAS-P4-039 closed, D-2, and the C8 release

The owner accepted Assignment 76 and its verdict: `Gate-C-D4-46-Assignment-76-Consolidated-Independent-C7-Implementation-Review.md` (10,087 bytes, SHA-256
`b34c3fdf8c6db346f3aa213aaf800d7f7287f0dbd66fce88ba35cee26e4d5c49`).

- **C7: ACCEPTED** at exactly `33f541af61629b6868ebd53e1134b28a9eb5eedf`, within its released scope. No further C7 review
  is required.
- **GAS-P4-038 and GAS-P4-039: CLOSED** for the released product paths.
- **C5 remains ACCEPTED** at `3ec19aba4069ae7dd6d74bd192e70e588b4518ee`, although C7 moved its containment into shared
  code. **66-01 and 66-02 remain CLOSED.**

**Evidence and its limits (Assignment 76).** CI run `52021045788`: 1,267 tests in each of four cells (668 unit, 599
integration). The per-cell counts rest on the verified comparison and the job status, because raw job-log transfers
failed for the reviewer. The failures are injected above the driver; no network, process or server fault is qualified.
Removing only the notice to the lock survives the tests, because an independent check also contains the connection.
That transaction-scoped advisory locks end with their transaction is established from the source. Neither eviction nor
quarantine proves that a backend ended. A lost COMMIT answer on an ordinary path may stand for durable work.

**D-2 adopted for the product migrator:** `flyway.postgresql.transactional.lock=false`, that is, Flyway's supported
single-connection path with a session advisory lock. Before this, D-2 was approved for the feasibility branch only
(D4-40). This is a product-development decision. It authorizes no migration of a non-disposable archive and no product
control-schema migration.

**C8 released:** GAS-P4-037 and GAS-P4-040 together, as bounded by the Assignment 77 commission, with one consolidated
independent review. The owner continues to prefer safe refusal or a controlled shutdown to uncertain commitment or unsafe
reuse of a connection.

**Still outstanding:** preservation-window tokens, prefix and conversion; the C4 and Assignment 70 conversion conditions;
the exact OD-6 grants; OD-8 verification; administrative settlement, maintenance-entry safeguards and migration-corpus
admission (contract s.7.1, s.7.4); network, platform, deployment and activation qualification.

**Not released:** migration of a non-disposable archive, product control-schema migration, preservation-window conversion,
wiring or activation of C4 or C5, automatic reclaim, formal Gate B execution, persistent preparation, operational
qualification or expenditure.

**Holds after this entry:** C1 to C7 ACCEPTED (exact scopes). C8, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY
ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-037 and GAS-P4-040: OPEN. All D4-50B and D4-50D
fail-closed routes remain in force.

---

## Owner acceptance (2026-12-26, D4-46 Assignment 79): Gate C increment C8, GAS-P4-037 and GAS-P4-040 closed, and the C9 release

The owner accepted Assignment 78 and its verdict: `Gate-C-D4-46-Assignment-78-Consolidated-Independent-C8-Migration-Integrity-Review.md` (10,084 bytes, SHA-256
`b957aebe3f0aba0b7388aaf229b59d009184e3a98d4e5382e89f21e62b1dc4c6`).

- **C8: ACCEPTED** at exactly `c4dfc65dd404d2cf752aca149ee4fd2e5b5a771a`, within its released product-migrator scope. No
  further C8 review is required.
- **GAS-P4-037 and GAS-P4-040: CLOSED** for the released product migrator and the current transactional corpus
  (V0001 to V0025).

**Evidence and its limits (Assignment 78).** CI run `52039523773`: 1,302 tests in each of four cells (685 unit, 617
integration). The counts rest on the verified comparison, because the raw job logs were unavailable to the reviewer. The
command-line message was not fault-tested. The JDBC failures are controlled; no real network, server or process fault is
qualified. The timed observation alone does not identify what the second migrator waits for. A raw handle (`unwrap`,
COPY) could bypass the guard. Neither the message nor a status query is the settlement of contract s.7.4.

**Still outstanding, migration corpus:** authenticated corpus and parser admission; rejection or containment of COPY,
bypass-capable callbacks, nontransactional scripts and transaction-control statements before admission.
**Settlement:** exact backend and transition recording; independent confirmation of absence; checksum, prefix and
kind-specific receipt reconciliation. **Maintenance and activation:** maintenance entry and the exclusive fence; pristine
bootstrap and legacy transition; the exact OD-6 grants; OD-8 verification; preservation-window conversion; operational
qualification.

**C9 released:** the ingest and repair windows (Assignment 60 s.7, Group 2), as bounded by the Assignment 79 commission:
development and isolated testing under D4-51, with one consolidated independent review. The converted paths run only in a
structurally isolated assembly on disposable databases and storage. Ordinary product entry points do not activate them.

**Not released:** product control-schema migration, operational activation or deployment, preservation effects against a
non-disposable archive, automatic reclaim, full conversion of Group 3 or Group 4, formal Gate B execution, persistent
preparation, empirical qualification or expenditure.

**Holds after this entry:** C1 to C8 ACCEPTED (exact scopes). C9, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY
ACCEPTED (D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-004: OPEN. All D4-50B and D4-50D fail-closed routes
remain in force.

---

## Owner acceptance (2026-12-27, D4-46 Assignment 83): Gate C increment C9, 80-01 and 80-02 closed, and the C10 release

The owner accepted Assignment 82 and its verdict: `Gate-C-D4-46-Assignment-82-Focused-Independent-C9-Durability-Confirmation.md` (7,857 bytes, SHA-256
`646a2e25067d193a45cdcb8ef7f0247bd8f75812d0a44ae363c18501e95ffcd2`).

- **C9: ACCEPTED** at exactly `4f0a62b8cea042c7c8273587f57e611fbb39811d` (corrected), within its released scope: the
  isolated ingest and repair windows. No further C9 review is required.
- **Findings 80-01 and 80-02: CLOSED.**
- **C9 stays structurally isolated.** The implementation with durable ownership is a test source; no product entry point,
  wiring or setting can select it (D4-51). This acceptance activates nothing.

**Evidence and its limits (Assignment 82).** CI run `52101593477`: 1,383 tests in each of four cells (692 unit, 691
integration). The counts rest on the supplied comparison of the test reports; the reviewer did not recount the raw XML.
Exceptions stand in for failed durability calls: no physical fault, platform guarantee or hosted rerun is claimed. Two
staging controls and the ancestor control model the former release rule; they do not run the former executable. The
architecture rule guards the named calls in seven classes and does not claim to find future helpers. On Windows a
directory flush is a no-op, and a protected file reopened for reading gives no independent assurance of a renewed force.
Historical durability, storage errors reported late despite a later successful call, and shared protection against
destruction remain inherited-state or qualification obligations.

**C10 released:** GAS-P4-041 and GAS-P4-043 together, as bounded by the Assignment 83 commission: staging, promotion and
retry durability of the ordinary product, reusing the C9 storage primitives, with one consolidated independent
implementation review. The stronger C9 rule stays: a durability failure within an ownership interval is not cleared by later
success. The ordinary product gets no token protocol and no durability journal.

**Still outstanding.** *Preservation:* Group 3 and Group 4 conversion (quarantine, administration, integrity, destruction),
retirement of legacy pending generations and Wh1b coverage, the implicit-lock audit. *Recovery:* reclaim and the settlement
of unknown outcomes; a kept token can strand work until then. *Maintenance:* maintenance entry, control-schema migration and
the migration-corpus obligations of the Assignment 79 entry. *Qualification:* the exact OD-6 grants, OD-8 host verification,
platform and storage qualification. *Activation:* every step of D4-51F.

**Not released:** product control-schema migration, wiring or activation of durable ownership, automatic reclaim, further
preservation-window conversion, persistent preparation, formal Gate B execution, empirical qualification or expenditure.

**Holds after this entry:** C1 to C9 ACCEPTED (exact scopes). C10, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED
(D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-004, GAS-P4-041, GAS-P4-042 and GAS-P4-043: OPEN. All D4-50B and
D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-27, D4-46 Assignment 85): Gate C increment C10, OD-2 for administration, and the C11 release

The owner accepted Assignment 84 and its verdict: `Gate-C-D4-46-Assignment-84-Consolidated-Independent-C10-Ordinary-Product-Durability-Review.md` (9,602 bytes, SHA-256
`5813bd0eeea17ad8da01166210dea87d411f801cc9048f4795f18d2ec354a238`).

- **C10: ACCEPTED** at exactly `4daf3d5ba4810f2c83ac895a06d6ed647311ee85`, within its released ordinary-product durability
  scope. No further C10 review is required.
- **GAS-P4-041 and GAS-P4-043: CLOSED** within that scope.
- **GAS-P4-044: raised to MAJOR** for its destruction consequence. Its quarantine and destruction components are kept apart;
  it stays OPEN.

**Evidence and its limits (Assignment 84).** CI run `52162388664`: 1,436 tests in each of four cells (697 unit, 739
integration). The counts rest on the supplied comparison of the test reports; the reviewer did not recount the raw XML.
Neither the injected exceptions nor the two mutations qualify physical storage, and six controls model the former omissions
through an observer. The architecture rule guards two named calls; it cannot detect every raw filesystem or SQL bypass.
Administrative cleanup relies on the existing exclusion by its callers. Windows gives no directory durability and no assured
renewed force through a protected file's read handle. Earlier staging, committed or published content, shared originals,
the provisioning of staging and volume markers, and real storage behaviour after an error are outside the proof.

**OD-2 adopted for administrative retry and closure.** The bounded conflict handling of D-LP-3 applies to the administrative
retry and closure windows under Architecture C:
- No more than three attempts, where changed membership or an equivalent failed revalidation requires rediscovery after an
  established complete rollback.
- Each attempt establishes its authority, the applicable authorization and the complete required lock population again.
- After three abandoned attempts, a truthful and suitably restricted conflict or pending-work result.
- It does not authorize repeating an uncertain COMMIT, an unresolved storage effect, a lost ownership interval or a physical
  mutation that was completed before.
- The accepted behaviour for restricting a File is unchanged.

**GAS-P4-042, a superseded repair.** When it is conclusively established that another completed repair superseded a repair, that
repair becomes visibly **BLOCKED**, and so eligible for an authorized cancellation. Its claim and the accountability for its
physical copy are kept until that settlement. Its copy is not discarded, overwritten, adopted or released merely because the
other repair completed.

**C11 released**, as bounded by the Assignment 85 commission: the remaining Group 3 preservation windows and their direct
dependencies in the isolated assembly (quarantine intent, movement, settlement and reconciliation; unresolved objects;
administrative retry and cancellation; integrity and recorded-missing reconciliation; the dependent ingest and repair
continuations), the quarantine component of GAS-P4-044 also in the ordinary product, and one consolidated independent
implementation review after completion.

**Still outstanding.** *Preservation:* Group 4 conversion (destruction), including the destruction component of GAS-P4-044;
the implicit-lock audit. *Recovery:* reclaim and the settlement of unknown outcomes; a kept token can strand work until then.
*Maintenance:* maintenance entry, control-schema migration, admission of historical overlaps, and the migration-corpus
obligations of the Assignment 79 entry. *Qualification:* the exact OD-6 grants, OD-8 host verification, platform and storage
qualification. *Activation:* every step of D4-51F.

**Not released:** product control-schema migration, wiring or activation of durable ownership, automatic reclaim, full
destruction-window conversion, Group 5 maintenance and deployment, formal Gate B execution, persistent preparation,
operational or empirical qualification, or expenditure.

**Holds after this entry:** C1 to C10 ACCEPTED (exact scopes). C11, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED
(D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-004, GAS-P4-042 and GAS-P4-044: OPEN. All D4-50B and D4-50D
fail-closed routes remain in force.

---

## Owner acceptance (2026-12-28, D4-46 Assignment 89): Gate C increment C11, and the C12 release

The owner accepted Assignment 88 and its verdict: `Gate-C-D4-46-Assignment-88-Focused-Independent-C11-Physical-Evidence-Revalidation-Confirmation.md` (9,696 bytes, SHA-256
`98a3583c3dafa0b8a1eb970997bf13649363f0dbd650abf63ad5baae93fa220f`).

- **C11: ACCEPTED** at exactly `655ac6dde5773545ccf11a0e1665594fc317f86f`, within its released scope: the isolated Group 3
  development and the applicable ordinary-product changes. No further C11 review is required.
- **86-01: CLOSED. GAS-P4-042: CLOSED** for the accepted supersession predicate and cancellation route.
- **GAS-P4-044, quarantine component: CLOSED** for the reviewed paths. **Its destruction component stays MAJOR and OPEN.**

**The observation-to-commit limitation is accepted** within the adopted operational trust assumptions. The bytes are hashed
before the transaction; under its locks presence, type, size, times and any file key are compared. A same-size change that
keeps every compared attribute, silent corruption, or a change after the last probe can escape detection. Supported writers
are excluded by the operation interval, the claims and the content lock; deliberate privileged substitution is outside A-8.

**Evidence and its limits (Assignment 88).** CI run `52225077460`: 1,540 tests in each of four cells (698 unit, 842
integration). The counts rest on verified summaries and the supplied comparison; the reviewer did not recount the raw XML.
Against the reviewed code, 49 of the 57 new cases fail on both Linux cells; there is no such credit for Windows, whose two
cells were cancelled. The replies that leave a settlement unknown cover the first attempt only. The schedules are controlled:
they qualify no real storage, network, process or power behaviour. Windows keeps its directory-flush limitation.

**GAS-P4-004 stays OPEN** for ordinary exposure, admission of historical overlaps, unconverted writers and activation.

**C12 released**, as bounded by the Assignment 89 commission: in the isolated assembly, reclaim (T-6) with exclusion of the
former writer, recovery of reclaimed operations, destruction and their direct dependencies; in the ordinary product, the
directly related destruction durability corrections; and one consolidated independent implementation review after completion.

**Still outstanding.** *Preservation:* C12 and its review. *Maintenance:* maintenance entry, control-schema migration, admission of
historical overlaps, and the migration-corpus obligations of the Assignment 79 entry. *Qualification:* the exact OD-6 grants,
OD-8 host verification, process, platform and storage qualification. *Activation:* every step of D4-51F.

**Not released:** operational or production reclaim, automatic reclaim on Windows, product control-schema migration, wiring or
activation of durable ownership, Group 5 maintenance and deployment, prototype transfer from the feasibility branch, formal
Gate B execution, persistent preparation, operational or empirical qualification, or expenditure.

**Holds after this entry:** C1 to C11 ACCEPTED (exact scopes). C12, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED
(D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-004 and GAS-P4-044 (destruction): OPEN. All D4-50B and D4-50D
fail-closed routes remain in force.

## Owner disposition (2026-12-29, D4-46 Assignment 91): Assignment 90 review, and the correction of 90-01

The owner accepted Assignment 90 as completed independent review work and kept its verdict, **CORRECTIONS REQUIRED**:
`Gate-C-D4-46-Assignment-90-Consolidated-Independent-C12-Reclaim-Recovery-and-Destruction-Review.md` (14,026 bytes, SHA-256
`e5129f66a26e65d09a13b163ed7a3ed9dd449fe63aecbf56dd1b52361caa5d14`), at the executable `b979ce9377556e15cb0cdb528ffdaba538db2e33`.

- **C12: acceptance withheld** pending resolution of finding 90-01. The C12 determinations that the review supports independently
  are accepted.
- **90-01: OPEN.** One bounded correction of the shared connection-resource deficiency and its direct dependencies is authorized,
  then one focused independent confirmation. No comprehensive C12 review is repeated.
- **GAS-P4-044, destruction component: CLOSED** within the independently established durability correction, independently of 90-01.
  Excluded: destructions completed earlier, the accepted Windows directory-flush limitation, and real storage qualification. The
  quarantine component was closed by Assignment 89, so GAS-P4-044 is closed in both components.
- **GAS-P4-004 stays OPEN.** C1 to C11 stay accepted.

**Not released:** relaxation of a governing requirement, Group 5, product control-schema migration, operational activation or
automatic reclaim, historical admission, persistent preparation, formal Gate B execution, empirical qualification, expenditure, or
a further change of the CI workflow (its 75-minute limit stays).

**Holds after this entry:** C1 to C11 ACCEPTED (exact scopes). C12, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED
(D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-29, D4-46 Assignment 93): Gate C increment C12, and the bounded C13 release

The owner accepted Assignment 92 and its verdict: `Gate-C-D4-46-Assignment-92-Focused-Independent-C12-Connection-Resource-Confirmation.md` (8,534 bytes, SHA-256
`d3714aed10f45a98fd3774fc715af710eafb7da2d18ba29bbabe5038638a78f6`).

- **C12: ACCEPTED** at exactly `0a20d254f3b1311fe469939f44353b06d19f088a`, within its released development scope. No further C12
  review is required.
- **90-01: CLOSED.** The scoped closure of GAS-P4-044 (Assignments 89 and 91) is preserved.
- **GAS-P4-004 stays OPEN** for ordinary exposure, admission of historical overlaps, and activation.

**Evidence and its limits (Assignment 92).** CI run `52473496952`: 1,697 tests in each of four cells (737 unit, 960 integration).
The hosted totals and the continuity of the population rest on the supplied comparison and the reviewed counting script; the
reviewer did not recount the hosted XML and ran nothing. The connection bound concerns the number of participants. It is no global
concurrency limit, no constant number of locks and no guarantee of progress during infrastructure failure. A shared reclaim still
uncertain at its deadline was not exercised.

**C13 released**, as bounded by the Assignment 93 commission: the Group 5 maintenance and deployment facilities, structurally
isolated from operational use and tested only on disposable databases, storage and installation fixtures.
- **OD-6 checkpoint.** Privilege-dependent behaviour is implemented only after the owner has explicitly adopted the exact grants.
- One consolidated independent C13 implementation review is recommended after completion; no correction cycle is presumed.

**Not released:** relaxation of a governing requirement, an active product control-schema migration, maintenance of a real archive,
changes of operational database roles, operational backend termination, actual historical admission or rebind, operational
activation, formal Gate B execution, persistent preparation, empirical qualification, or expenditure.

**Holds after this entry:** C1 to C12 ACCEPTED (exact scopes). C13, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED
(D4-50A only). AU-9: NOT AUTHORIZED. WP2: HOLD. GAS-P4-004: OPEN. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner decision (2026-12-29, D4-46 Assignment 93): OD-6 exact privilege allocation

**ADOPTED by the owner, for development only.** The adopted text is `OD-6-Proposed-Exact-Grants.md` (3,704 bytes, SHA-256
`a2f9fae1d5dd6495c5bf7f59473c5ce3a328f38dd5b7b1e84e5e90c168adc9c4`), in the Assignment 93 record folder. Its heading "NOT ADOPTED"
predates this decision; this entry is the adoption record. The exact SQL is repeated here so that the register is complete.

**Provisioning**, once, by the DBA. The DBA retains initial provisioning authority and the ownership of the database:

```sql
CREATE ROLE <admin>   LOGIN   NOSUPERUSER CREATEROLE   NOCREATEDB NOREPLICATION NOBYPASSRLS;
CREATE ROLE <runtime> NOLOGIN NOSUPERUSER NOCREATEROLE NOCREATEDB NOREPLICATION NOBYPASSRLS;
GRANT <runtime> TO <admin> WITH ADMIN OPTION, INHERIT TRUE, SET FALSE;
REVOKE ALL ON DATABASE <db> FROM PUBLIC;
GRANT CONNECT ON DATABASE <db> TO <admin>, <runtime>;
CREATE SCHEMA gas AUTHORIZATION <admin>;          -- new installation
```

For an existing installation, with services stopped: the schema `gas` and every object in it are transferred to the administrative
role, the database to the DBA, and the former single role is retired (NOLOGIN, password removed, no privileges left). The transfer is
refused if that role still has a session, is a superuser, or owns objects in the database outside `gas`.

**Administrative role:** owner of `gas`; LOGIN/NOLOGIN of the runtime role; termination of the runtime role's sessions. Not granted:
`pg_signal_backend`, `pg_read_all_stats`, ownership of the database, CREATE on the database. The owner accepts its `CREATEROLE` and its
administration of the runtime role within the trusted-administration model.

**Runtime role**, granted by the administrative role after the migrations:

```sql
GRANT USAGE ON SCHEMA gas TO <runtime>;
GRANT SELECT ON schema_identity, friendly_id_series, flyway_schema_history, installation_state,
  parentage_qualifier, person_name_type, place_name_type, place_type, relationship_type TO <runtime>;
GRANT SELECT, INSERT ON capture_session_group, change_history, file_derivation, file_operation_event, file_upload_batch,
  grouping_run_group, historical_date, integrity_finding_observation TO <runtime>;
GRANT SELECT, INSERT, UPDATE ON app_user, archival_file, archival_record, background_job, capture_session, citation,
  file_content, file_content_generation, file_operation, grouping_run, integrity_finding, integrity_scan,
  quarantine_object, record_classification, record_role_type, repository, source, storage_volume, unresolved_object TO <runtime>;
GRANT SELECT, INSERT, UPDATE, DELETE ON file_capture_context, record_file, record_role, worker_presence TO <runtime>;
GRANT SELECT, INSERT, DELETE ON physical_location_owner TO <runtime>;
GRANT SELECT, UPDATE (archive_name, ingestion_volume_id, row_version) ON archive_instance TO <runtime>;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA gas TO <runtime>;
```

No access to `maintenance_receipt`; no DDL, TRUNCATE, temporary tables, `setval` or creation of the archive row.

**Conditions of the adoption:**
1. The runtime allocation is preserved exactly; no privilege is widened silently.
2. PostgreSQL roles are cluster-wide: unrelated installations must not be affected.
3. Administrative termination is limited to the intended runtime sessions.
4. Effective privileges are verified, including inherited privileges, PUBLIC grants and access through functions or triggers.
5. The ordinary application's writers are shown to work under the adopted grants.
6. The ownership transfer of an existing installation is verified in disposable fixtures.
7. Fail-closed behaviour and structural development isolation are preserved.

**Not granted:** operational qualification, installation, migration, deployment or activation. All holds and expenditure restrictions
of the entry above stay in effect.

---

## Owner disposition (2026-12-29, D4-46 Assignment 95): Assignment 94 review, and the correction of 94-01 to 94-04

The owner accepted Assignment 94 as completed independent review work and kept its verdict, **CORRECTIONS REQUIRED**:
`Gate-C-D4-46-Assignment-94-Consolidated-Independent-C13-Maintenance-and-Deployment-Review.md` (15,053 bytes, SHA-256
`64945d84f64232d7b4c139b47d5112565f7336d22086012a5afa82430b881259`), at the executable `834ee192746879029bd6397a6a669217af68c579`.

- **94-01 to 94-04: OPEN.** One bounded correction of all four together is authorized; one focused independent confirmation is then
  to be recommended. No comprehensive C13 review and no automatic further correction cycle is authorized.
- The C13 determinations that the review supports independently, the acceptance of C1 to C12 and all earlier closures are kept.
- The maintenance architecture, the exact OD-6 privilege allocation and the direction for a much simpler, more directly supervised
  verification process are kept. **GAS-P4-004 stays OPEN.**

**Not released:** relaxation of a governing requirement, expansion of the OD-6 privileges, activation of a maintenance host, product control-schema
migration, maintenance, admission or rebinding of a real archive, operational deployment, Group 7, formal Gate B execution, persistent
preparation, empirical qualification, or expenditure.

**Holds after this entry:** C1 to C12 ACCEPTED (exact scopes). C13, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9:
NOT AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

## Owner disposition (2026-12-29, D4-46 Assignment 97): Assignment 96 confirmation, 94-03 closed, restoration requirement

The owner accepted Assignment 96 as completed independent confirmation work:
`Gate-C-D4-46-Assignment-96-Focused-Independent-C13-Correction-Confirmation.md` (11,003 bytes, SHA-256
`808e2764ee235bc457c70be8cc7bb8cfa838ff4cfd722340721f7b4912a3d773`), at the executable `9a7b7809bd8950696cdff9838f5216fc76180365`.

- **94-03: CLOSED.** GAS-P4-004 stays OPEN.
- **94-01, 94-02 and 94-04: OPEN** for their residual components. The components that were independently found resolved are preserved.
- **C13 acceptance stays withheld.** One bounded consolidated correction of the three residuals is authorized; one focused independent confirmation is then to be
  recommended. No comprehensive C13 review and no automatic further correction cycle is authorized.
- **Requirement after a whole-server restoration (adopted).** Following any whole-server restoration, keep runtime excluded, invalidate pending exit authority and undertake full
  maintenance and validation before service admission. This is accepted within the trusted-administration boundary. Automatic detection of
  an indistinguishable physical restoration is neither required nor claimed. It does not replace the ordinary verification of an interrupted exit.

**Not released:** relaxation of a governing requirement, expansion of the OD-6 privileges, reopening of C1 to C12 or 94-03, real maintenance-host integration or activation, product
control-schema migration, maintenance, admission or rebinding of a real archive, operational deployment, Group 7, formal Gate B execution,
persistent preparation, empirical qualification, or expenditure.

**Holds after this entry:** C1 to C12 ACCEPTED (exact scopes). C13, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9:
NOT AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

## Owner acceptance (2026-12-30, D4-46 Assignment 99): Gate C increment C13, and the C14 release

The owner accepted Assignment 98 and its verdict: `Gate-C-D4-46-Assignment-98-Focused-Independent-C13-Residual-Confirmation.md` (8,079 bytes, SHA-256
`61177cce84f09d03281d6ee687ef74d100451a024dfd78654fdfc845bdf7f1bb`).

- **C13: ACCEPTED** at exactly `f7909e8c7c1b8ac9c5e5944500847971fa175daf`, within its released development scope.
- **94-01, 94-02 and 94-04: CLOSED.** The closure of 94-03 and all earlier acceptances are preserved.
- **GAS-P4-004 stays OPEN:** the ordinary product's exposure, admission of historical overlaps, and activation.
- The restoration requirement of Assignment 97 stays in effect.

**Evidence and its limits (Assignment 98).** CI run `52686619269`, attempt 1: 1,916 tests in each of four cells (791 unit, 1,125 integration). The hosted
totals and the continuity of the baseline rest on the comparison records; the reviewer did not recount the hosted XML and ran nothing.
Observations of the host are simulated. The results on the reviewed code for 94-02 are of the decision predicate, not 18 complete runs. The old
privilege test stops at its first assertion. The interrupted local maintenance log has six passes, not the five that Assignment 97 reported, and gets no
credit as a complete suite.

**C14 released**, as bounded by the Assignment 99 commission: one integrated product candidate from the accepted components C1 to C13, in a development-only
assembly that is structurally isolated from the ordinary product and runs only against disposable databases, storage and installation
fixtures. The control migration stays outside the product's migration corpus. One consolidated independent C14 review is to be recommended; no correction
cycle is presumed.

**Not released:** relaxation of a governing requirement, privilege expansion, an active product control-schema migration, maintenance or conversion of a real
archive, operational historical admission or reclaim, operational deployment or activation, formal Gate B execution, persistent preparation,
empirical qualification, or expenditure.

**Holds after this entry:** C1 to C13 ACCEPTED (exact scopes). C14, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT
AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner disposition (2026-12-30, D4-46 Assignment 101): Assignment 100 accepted as review work, and one C14 correction increment

The owner accepted Assignment 100 as completed independent review work and retains its verdict, **CORRECTIONS REQUIRED — MATERIAL C14 DEFECT**:
`Gate-C-D4-46-Assignment-100-Consolidated-Independent-C14-Integration-Review.md` (15,724 bytes, SHA-256
`5393711d6495e5b3363d6b7916cee9f0a4d3a2bfa68313b8925a3f62c9b46ad2`), of the executable
`b6295c3f97792c6d7c4dd1dc9ebdae8af30fd3d9`. **C14 acceptance stays withheld.**

- **100-01 to 100-04: OPEN.** They are transcribed verbatim in `PHASE-4-GATE-C-CORRECTIONS.md`.
- **Released: one consolidated correction increment** for 100-01 to 100-04, 53-01 and GAS-P4-045. Where the authority to go on with an exit is not
  positively established, the owner prefers conservative refusal and complete maintenance over added recovery machinery.
- **53-01:** a bounded checkout for renewals alone, in the ordinary product and in the candidate. It gives no guarantee during an outage or under
  arbitrary contention.
- **GAS-P4-045:** the narrow correction. Ownership is given up in the normal way only after an established failure without an unresolved effect and with
  current ownership verified. A known failure of required durability stays adverse. An uncertain COMMIT is resolved by authoritative transaction evidence
  where that is possible; otherwise it is retained and contained. No automatic reclaim, no recovery subsystem, no exception to durability.
- **GAS-P4-046:** the policy "pool capacity less four" is retained, subject to 100-04. A pool that cannot leave the reserve receives nothing; one is
  not forced. The reserve is no guarantee for the whole system.
- **Preserved:** the acceptance of C1 to C13 in their exact scopes, all earlier closures, and what Assignment 100 established independently for C14.
  **GAS-P4-004 and GAS-P4-005 stay OPEN.** After restoration of a whole server, complete maintenance is always required.

**Not released:** relaxation of a governing requirement, privilege expansion, reopening of accepted scopes, an active control-schema migration of the
ordinary product, maintenance or historical admission of a real archive, operational deployment or activation, automatic reclaim, formal Gate B
execution, persistent preparation, empirical qualification, further expenditure, a comprehensive C14 rereview, or an automatic further
correction cycle.

**Holds after this entry:** C1 to C13 ACCEPTED (exact scopes). C14, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT
AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner disposition (2026-12-30, D4-46 Assignment 103): Assignment 102 accepted as confirmation work, and one residual C14 correction

The owner accepted Assignment 102 as completed independent confirmation work and retains its verdict, **OWNER DISPOSITION REQUIRED — MATERIAL BLOCKER
REMAINS**: `Gate-C-D4-46-Assignment-102-Focused-Independent-C14-Correction-Confirmation.md` (12,095 bytes, SHA-256
`a387174c57add57792f99cef270a72c6ae25e990a77b41918ce4b25b320d578b`), of the executable `0759a7737c9e43a2226fde5d71051e1219fc0ff0`.
**C14 acceptance stays withheld.**

| Item | Disposition |
|---|---|
| 100-01, 100-04, 53-01 | **CLOSED** within the scopes that Assignment 102 established independently |
| GAS-P4-046 | **CLOSED** within the integrated development scope |
| 100-03 | The identification of the running package is preserved as resolved. The rest, agreement with what the installed services run, stays **OPEN** with 100-02 |
| 100-02 | **OPEN** |
| GAS-P4-045 | **OPEN** |

- **Released: one narrowly bounded correction** of the two remaining boundaries: exact agreement of the maintenance target with the installed services, and
  unresolved physical effects that nothing later erases. The owner prefers conservative refusal to further recovery or deployment architecture; support
  for links, junctions or ambiguous aliases is not required.
- **Rules for failures (GAS-P4-045):**
  1. A refusal positively established before any physical effect, or another independently established absence of effect: normal checked release, only if no
     earlier request or effect is unresolved.
  2. A changed or unreadable object, an ambiguous failure of a callback, or any other unsettled effect: ownership stays.
  3. A failure of required durability: ownership stays.
  4. A confirmed rollback counts for the database only and does not show that storage is settled.
  5. A confirmed commit counts within the authoritative database and transaction, not in place of physical settlement.
  6. An unknown, forgotten, contradictory or pending outcome: ownership stays, and the uncertainty is contained.
  7. The process ends: ownership stays.

  A returned storage exception, an unchanged path or unchanged metadata is not sufficient evidence. Where the kind of an exception cannot establish that
  nothing was done, it gives no release. That operations therefore stay blocked is accepted within C14's isolated development scope; it is **not** an
  operational recovery route. Supervised offline resolution remains the way, where storage exclusion and the outcome can be established.
- **Mandatory full maintenance.** After a whole server was restored, or if the attempt record and the exit witness may have been set back together, complete
  maintenance is mandatory: the runtime stays excluded, and any pending exit is invalidated before the full maintenance and validation. No protection
  against a coordinated rollback by a privileged person is claimed.
- **Preserved:** the measured envelope of the renewal with its limits (53-01), the upload policy "pool capacity less four" (GAS-P4-046), the acceptance of C1 to
  C13 in their exact scopes, and all earlier closures. **GAS-P4-004 and GAS-P4-005 stay OPEN.**

**Not released:** relaxation of a governing requirement, privilege expansion, reopening of C1 to C13 or of resolved C14 findings, an active control-schema
migration of the ordinary product, maintenance or conversion of a real archive, historical admission, operational deployment or activation,
automatic reclaim, a new recovery subsystem or further storage-exclusion machinery, formal Gate B execution, persistent preparation, empirical
qualification, further expenditure, a comprehensive C14 rereview, or an automatic further correction cycle.

**Holds after this entry:** C1 to C13 ACCEPTED (exact scopes). C14, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT
AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner disposition (2026-12-31, D4-46 Assignment 105): Assignment 104 accepted as confirmation work, and the correction of concealed retries

The owner accepted Assignment 104 as completed independent confirmation work, of the executable `005ebc418096b955c1cbd1cf1fd2784573160c0a`. Its verdict is
**OWNER DISPOSITION REQUIRED — MATERIAL BLOCKER REMAINS**:
`Gate-C-D4-46-Assignment-104-Focused-Independent-C14-Residual-Confirmation.md` (9,269 bytes, SHA-256
`7affa61eaad14bc7e33a25658cba942cca4b51f6994ca6fd182d2e18676b2d3d`). **C14 acceptance stays withheld.**

| Item | Disposition |
|---|---|
| 100-02, 100-03 | **CLOSED** within the isolated C14 development scope |
| 100-01, 100-04, 53-01 | Closure preserved |
| GAS-P4-046 | Closure preserved, within the integrated development scope |
| GAS-P4-045 | **OPEN**, and blocks the acceptance of C14 |

- **Rejected: the Windows retry exception.** That Windows says a file is "being used by another process" does not show that the request did nothing.
- **Rule (GAS-P4-045).** A failed storage attempt whose no-effect outcome has not been positively established remains unresolved, regardless of subsequent
  successful retries. Conservative refusal, or recording the failure before the retry, is sufficient. The narrow treatment of an exclusive creation that found
  something is kept. No further message is to be shown safe, and no native dependency, automatic recovery or ownership machinery is to be added.
- **Released: one narrowly bounded correction** of unresolved storage attempts that retries conceal, with its tests; and the limit of the ordinary CI jobs is raised
  from 75 to **90 minutes**, published together with it. Matrix, runners and test selection stay.
- **Preserved:** mandatory full maintenance after a whole server was restored, or if the maintenance record and the exit witness may have been set back together
  (Assignment 103). C1 to C13 stay accepted in their exact scopes. **GAS-P4-004, GAS-P4-005 and GAS-P4-047 stay OPEN.** All deferred requirements on installation, storage
  exclusion, supervised resolution and activation stay in force.

**Not released:** relaxation of a governing requirement, further ownership architecture, a control-schema migration of the product, operational wiring or activation,
automatic reclaim of unresolved physical effects, formal Gate B execution, persistent preparation, operational or empirical qualification, further
expenditure, a comprehensive C14 review, or a subsequent assignment.

**Holds after this entry:** C1 to C13 ACCEPTED (exact scopes). C14, WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT
AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance (2026-12-31, D4-46 Assignment 107): Gate C increment C14, and GAS-P4-045 closed

The owner accepted Assignment 106 and its verdict, **ACCEPT — READY FOR OWNER C14 ACCEPTANCE CONSIDERATION**:
`Gate-C-D4-46-Assignment-106-Focused-Independent-GAS-P4-045-Closure-Confirmation.md` (7,183 bytes, SHA-256
`1d88349d889ecc7de97fe3c324f333e62518edb03a5e709f027c29b022b28ca8`).

- **C14: ACCEPTED** at exactly `66b83d5f9a55adc3595c56fecdbd76dd18092a02`, within its isolated development scope. The C14 development review is
  concluded: no further correction, comprehensive review or regression is required on the established evidence.
- **GAS-P4-045: CLOSED** within that scope. Conservative retention of ownership after an unresolved storage failure is accepted as a development
  behaviour. It is not an operational recovery route.
- **Preserved:** the acceptance of C1 to C13 in their exact scopes, and the closures of 100-01 to 100-04, 53-01 and GAS-P4-046 in theirs.
- **The development sequence C1 to C14 is complete.** That accepts neither Gate C nor WP1.
- **OPEN:** GAS-P4-004, GAS-P4-005 and GAS-P4-047.

**Evidence and its limits (Assignment 106).** CI run `52994461978`, attempt 1: 2,086 tests in each of four cells (813 unit, 1,273 integration), 0 failures, 0 skipped.
The counts rest on retained reports and extracts; the reviewer did not recount the XML and ran nothing. The failures are controlled injections: no device or operating
system is qualified. Linux shows a terminal failure, not a repetition. Observers that record nothing remain possible and are used only for maintenance files that no
operation owns. A separate local run had 70 of 73, with three database connection errors; the affected groups passed when repeated. The full integration suite was not run locally.

**Still in force.** The structural isolation of the candidate (D4-51D); mandatory full maintenance after a whole server was restored or a joint rollback is suspected
(Assignments 97 and 103); no automatic reclaim. Not qualified or not done: storage exclusion, supervised resolution, the installed fence, host and process identity, evidence from a
real installation, historical admission, and approval of a production corpus. Activation needs its own decision (D4-51F).

**Not released:** further C14 work, new tests or hosted qualification, a control-schema migration of the product, access to a real archive, operational activation, formal
Gate B execution, persistent preparation, or expenditure.

**Holds after this entry:** C1 to C14 ACCEPTED (exact scopes). WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT AUTHORIZED. WP2: HOLD, pending
owner disposition. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner decision and release (2026-12-31, D4-46 Assignment 108): WP1 closing increment, its review plan and the migration numbers

The owner accepted Assignment 107 (record of 17,729 bytes, SHA-256 `97ba65cd2c678a58ed146da625830e0732e917174bbac5cb76931662293a2a46`), released the **WP1
closing increment** described there (section 6) from `e979d4476ad3fe1c135d95014cf57012ed9060a7`, approved its consolidated independent review plan, and adopted the
migration-number decision.

**Migration numbers (owner's text).**

> WP2 through WP4 retain the product migration numbers assigned by the development plan. The first Architecture C control migration shall take the next
> available migration number after the last product migration when its incorporation into the product corpus is approved. The reference to V0001–V0025 in
> Architecture C Boundary Contract §7.5 B-3 shall mean the complete preceding approved product migration corpus at that time. Mechanical renumbering of the
> isolated development migration and its corresponding version and checksum references does not require reopening accepted increments. No previously applied
> migration shall be renumbered or rewritten. This decision does not authorize incorporation of the control migration into the product corpus. Defer the
> mechanical renumbering of the isolated development copy until necessary for WP2 compatibility.

**Released:** GAS-P4-004 in the ordinary product, without a schema, privilege or ownership change; the implicit-lock audit; the GAS-P4-047 test correction; the
parallel CI structure with an unchanged accepted population; tests, records, and publication on `phase-4` with ordinary CI.

**Review plan (EDI §10A.1).**

| | |
|---|---|
| Artifact and gate | The exact commit; Gate C and WP1, development scope only |
| Critical scope | WP1-R1, WP1-R2, WP1-R3 and F5-4 disposed of by name; the Historical Date model against plan §10; GAS-P4-004 in the ordinary product; the completeness of the implicit-lock audit |
| Evidence | Retained CI and accepted reviews; C1 to C14 are not reviewed again |
| Blocking | BLOCKING and MAJOR defects in that scope |
| Budget | One review, at most one consolidated correction (separately released by the owner), then confirmation of the corrected points only |
| Reserved to the owner | Every acceptance, and any further round |

**Not released:** WP2; reopening C1 to C14; a product control-schema migration; integration or activation of Architecture C; access to a real archive; automatic reclaim;
formal Gate B execution; persistent preparation or operational qualification; expenditure.

**Holds after this entry:** C1 to C14 ACCEPTED (exact scopes). GAS-P4-004, GAS-P4-005 and GAS-P4-047: OPEN. WP1 and Gate C: NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT
AUTHORIZED. WP2: HOLD. All D4-50B and D4-50D fail-closed routes remain in force.

---

## Owner acceptance and release (2026-12-31, D4-46 Assignment 110): D4-52, WP1 accepted in its development scope, WP2 released

The owner accepted Assignment 109 and its verdict: `D4-46-Assignment-109-Consolidated-Independent-WP1-Closing-Review.md` (14,726 bytes, SHA-256
`f952f4c951e8de4f6c9f1e9d2a164071bbe200fe982e6ce9be1654b4ee36ac63`). The reviewed record is that of Assignment 108 (15,508 bytes, SHA-256
`eeebfee136ba9d4519b8ce7b645ed770b5d33909f39e33e5224d51bf8a3d413c`).

### D4-52 (owner's text)

> **A. Gate C** is accepted in part: C1–C14 at their accepted commits and the WP1 closing increment at `91d83e1896b18953561121646da008e072b25e54`, within their established development scopes.
>
> Complete Gate C is not accepted.
>
> **B. Operational obligations** remain outstanding and are carried forward to a consolidated Architecture C activation work package.
>
> **C. WP1** is accepted within its development scope, including the Historical Date model, locking protocol and ordinary-product corrections.
>
> **D. WP2 — People** is released for development on `phase-4`, under the adopted Phase 4 Plan §4.2 and §10, against disposable databases only.
>
> **E. Existing operational restrictions** remain effective. Gate B remains partially accepted. AU-9 remains unauthorized. No real archive may use Phase 4 builds without separate owner authorization.
>
> No further WP1 development correction or independent review is required.

### Finding dispositions (owner)

| Finding | Disposition |
|---|---|
| WP1-R1 | Satisfied within development scope |
| WP1-R2 | CLOSED |
| WP1-R3 | CLOSED |
| F5-4 | Satisfied within development scope |
| Implicit-lock audit | Satisfied within the audited development scope |
| GAS-P4-004 | Ordinary-product development correction accepted; existing overlap and activation obligations remain OPEN |
| GAS-P4-047 | CLOSED |
| GAS-P4-005 | Remains OPEN for activation |

All previously accepted C1 to C14 scopes and established closures are preserved.

### Limits of the independent evidence (Assignment 109)

- The reviewer ran nothing. The totals (2,097 tests in each of four environments, CI run `53068368483`, attempt 1) rest on retained reports and job metadata, without a fresh count of the raw XML.
- Whether GitHub's branch protection requires **Complete regression** is unverified (HTTP 401). Until that is established, a successful result stays a directly supervised acceptance requirement.
- The list of accepted tests is a floor: a new test that is missing in every environment, in a class that otherwise reports, is not noticed by it.
- Which of the two causes of GAS-P4-047 occurred in the older CI run cannot be determined.
- No real archive was examined, and no billing total was available.

### Outstanding operational obligations (complete; carried to one Architecture C activation work package)

| # | Obligation | Governing text |
|---|---|---|
| 1 | GAS-P4-004: overlaps that already exist in a real archive, and the protections that come only with activation | Contract B-4, B-5 |
| 2 | GAS-P4-005: exclusion of older builds in a real installation | Contract §7.7 |
| 3 | Product assembly of Architecture C: runtime, maintenance host, attempt record, command-line and installer wiring, protected directories | Contract §6, §7, §10; D4-51D, F |
| 4 | The control migration in the product corpus: final number, content and the owner's approval of the corpus | Contract §7.1, §7.5; D4-51C; numbering decision, Assignment 108 |
| 5 | Qualification of the installed fence, host identity (OD-8) and process identity; Windows P1(5), W18 1(g) and L16 have no credit | Contract §6.3, §10.2; D4-34; D4-51B |
| 6 | Storage exclusion; automatic reclaim stays refused until then | Contract §5.5, P3 |
| 7 | Supervised resolution of retained operations, a condition of activation | Contract §5.7, §10.4 |
| 8 | The rest of formal Gate B: Windows P1, 28 dependent records per Windows cell, L16, V-H (5) and (6), P3, NAS, Track P, AU-7 | D4-50B, D, G |
| 9 | Historical admission of a real archive, after a read-only examination | Contract §8; D4-32 |
| 10 | A real installation: authorization and evidence | D4-51A, F |
| 11 | Runtime privileges for the tables of WP2 and later work packages: proposals are collected, OD-6 is unchanged | OD-6; contract §6.4 |
| 12 | The decision on integration and activation, naming mechanism, platforms and evidence | D4-51F |

Row 11 is new: it follows from the release of WP2 (Assignment 110 §8). Every fail-closed route of D4-50B and D4-50D stays in force, as does mandatory full maintenance after a whole server was
restored or a joint rollback is suspected (Assignments 97 and 103).

### Release of WP2 — People

**Released:** WP2 as in plan §4.2 and §10 and ADR-0012, with its interfaces, tests and documents; V0026 against disposable databases; the mechanical renumbering of the isolated control migration to the
next number; additions to the lock inventories; a **proposal** of the runtime privileges; publication on `phase-4` with ordinary CI; one consolidated independent implementation review.

**Not released:** WP3 or later work; reopening C1 to C14 or WP1; product assembly or activation of Architecture C; a control-schema migration in the ordinary product; access to a real archive; automatic
reclaim; formal Gate B execution; persistent preparation or operational qualification; expenditure.

**Holds after this entry:** C1 to C14 and the WP1 closing increment ACCEPTED (exact scopes). Gate C: ACCEPTED IN PART. WP1: ACCEPTED within its development scope. WP2: RELEASED for development, NOT
ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT AUTHORIZED. GAS-P4-004 (existing overlaps, activation) and GAS-P4-005: OPEN. WP3 and later: not released.

---

## Owner release (2027-01-01, D4-46 Assignment 112): bounded WP2 correction of 111-01 and 111-02

The owner accepted Assignment 111 as completed independent review work and retained its verdict, **CORRECTIONS REQUIRED**. Findings and responses: [`PHASE-4-WP2-CORRECTIONS.md`](PHASE-4-WP2-CORRECTIONS.md).

**Released:** one correction of 111-01 (the preferred Name is a row) and 111-02 (confidentiality of restricted identity decisions) with the directly related error handling; their tests; agreement of `CLAUDE.md` and
`AGENTS.md` with D4-52; publication on `phase-4` with ordinary CI. **Review plan (EDI §10A.1):** one focused independent confirmation of the two findings and their direct dependencies.

**Not released:** WP3 or later work; changes of product or control migrations; reopening WP1 or C1 to C14; changes of OD-6; integration or activation of Architecture C; access to a real archive; formal Gate B
execution; operational qualification; expenditure; a comprehensive WP2 review or a further correction cycle.

**Holds:** unchanged from D4-52. WP2: NOT ACCEPTED. 111-01 and 111-02: OPEN until independent confirmation and owner disposition.

---

## Owner acceptance and release (2027-01-01, D4-46 Assignment 114): WP2 accepted in its development scope, WP3 released

The owner accepted the **Assignment 113** focused independent confirmation and its verdict, **ACCEPT — READY FOR OWNER WP2 DEVELOPMENT ACCEPTANCE CONSIDERATION**
(8,502 bytes, SHA-256 `b4bf07574e7ff66b82132f6b25340ca28cc00cdf821b0fa100420887fc1d0e59`), on the builder's Assignment 112 record (11,130 bytes,
SHA-256 `bf37eff98b697cf378e2a833ca139c02af2cdb54c1a796ce749dac892f8dca7c`).

### Dispositions (owner)

| Item | Disposition |
|---|---|
| WP2 — People | **ACCEPTED within its authorized development scope**, at executable `eeac1ba2235105b4fd03d08fe866ab73f533ae3a`. The WP2 development review is concluded; no further correction or comprehensive review is required |
| 111-01 (the preferred Name is a row) | **CLOSED** |
| 111-02 (confidentiality of restricted identity decisions) | **CLOSED** |
| Error handling when a rejection arrives during the insert | Accepted |
| Abbreviated row label in the history (12 digits of the UUID) | Limitation accepted: the label determines neither a record's identity nor authority |
| Generic refusal beside a hidden decision | Accepted in its scope. Broader confidentiality obligations stay assigned to WP5 |

The determinations of Assignment 111 that the two findings do not affect are preserved, as is everything accepted for WP1 and C1 to C14.

### Evidence and limits of Assignment 113

- The reviewer worked read-only and ran no tests. The local comparisons of the corrected with the reviewed executable rest on retained records.
- Digests of 15 evidence files and 14 changed files matched. The reviewer recounted the eight CI archives of run `53147863765`: in each environment 2,205 tests (1,488 product and 717 candidate; 821 unit and 1,384
  integration), none missing, unexpected, duplicate, failed or skipped.
- The suffix of a history label has 48 bits and is not guaranteed to be unique.
- The late rejection is recognised only if PostgreSQL reports the function that raised it. Without that context the original error is passed on; nothing is stored.
- An Editor can still conclude from the generic refusal that something stands in the way of a pair.
- The branch protection of GitHub is unverified, and no billing total was available.

### Release of WP3 — Places

**Released:** WP3 as in plan §4.3, §5 and §10 and ADR-0012 §4, with the persisted parts of HD-7 and item 18 for Places, its interfaces, tests and documents; V0027 against disposable databases; the mechanical
renumbering of the isolated control migration (V0028) and of the synthetic later migration (V0029), both provisional; additions to the lock inventories; a **proposal** of runtime privileges; publication on
`phase-4` with ordinary CI. **Review plan (EDI §10A.1):** one consolidated independent implementation review.

**Not released:** WP4 or later work; reopening WP1, WP2 or C1 to C14; changes of OD-6 (the proposals for People and Places are kept for one adoption before activation); integration or activation of Architecture C; a control
migration in the ordinary product; access to a real archive; automatic reclaim; formal Gate B execution; persistent preparation or operational qualification; expenditure.

**Holds after this entry:** C1 to C14, WP1 and WP2 ACCEPTED within their development scopes. Gate C: ACCEPTED IN PART. WP3: RELEASED for development, NOT ACCEPTED. Gate B: PARTIALLY ACCEPTED. AU-9: NOT AUTHORIZED. GAS-P4-004
(remaining operational obligations) and GAS-P4-005: OPEN. WP4 and later: not released. The operational obligations listed under D4-52 stay outstanding, row 11 now with the proposals of both work packages.

---

## Owner release (2027-01-02, D4-46 Assignment 116): bounded WP3 correction of 115-01, 115-02 and 115-03

The owner accepted Assignment 115 as completed independent review work and retained its verdict, **CORRECTIONS REQUIRED**. Findings and responses: [`PHASE-4-WP3-CORRECTIONS.md`](PHASE-4-WP3-CORRECTIONS.md).

**Released:** one correction of 115-01 (restricted provenance), 115-02 (truthful reporting of cycles) and 115-03 (exact isolation exception) with their direct dependencies; their tests; documentation; publication on
`phase-4` with ordinary CI. **Review plan (EDI §10A.1):** one focused independent confirmation of the three findings.

**Not released:** WP4 or later work; changes of product or control migrations; broader restriction work; changes of OD-6; reopening WP1, WP2 or C1 to C14; integration or activation of Architecture C; access to a real
archive; formal Gate B execution; operational qualification; expenditure; a comprehensive WP3 review or a further correction cycle.

**Holds:** unchanged from Assignment 114. WP3: NOT ACCEPTED. 115-01, 115-02 and 115-03: OPEN until independent confirmation and owner disposition.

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
