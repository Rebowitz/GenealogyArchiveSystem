# D4-46 Assignment 5 — Design Revision Traceability

> **Traceability only. Not a normative specification.** The normative proposal is
> [`PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md`](PHASE-4-WP1-GATE-B-PREPARATION-CONTROL-SUBSYSTEM-DESIGN.md),
> Revision 2. That design is **PROPOSED — NOT APPROVED FOR IMPLEMENTATION**. Where this document and the design differ,
> the design governs. Nothing here closes a finding, approves a mechanism or authorizes any operation.

| Item | Identity |
|---|---|
| Authorization | D4-46AG (owner-approved 2026-12-16): Assignment 5, design revision only |
| Commission | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-5-DESIGN-REVISION-COMMISSION.md) (blob `5a0aca8c05addf212d956d732d12c10a7e54a2f5`, 68,270 bytes) |
| Independent review answered | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-4-INDEPENDENT-SUBSYSTEM-DESIGN-REVIEW.md) (blob `9907758acca85eac1cf1da27e3adbb3bb50aa4f6`, 61,561 bytes, SHA-256 `934a00e1c7feff200769266b4b142b11a4b429365f3837ead33c25266904c0a8`) |
| Revision 1 (superseded proposal) | Commit `bbbf2099f5756959a3be36acaf9ee559a6db3f4e`, blob `1c8b8ab3bdde3abe3c59c45997da580603e5b86d`, 183,205 bytes, SHA-256 `ceddc264e3f0c21a2e43011392233d5a7b83f17713d1024c9b2b6e08167ed1e7` |
| Commit A of this assignment | `29487a62f9a6808d137b97102ce511d8beba2b63` (parent `bbbf209`) |
| Next step | Focused independent re-verification (Assignment 6), **on hold** pending explicit owner release (D4-46AH) |

---

## 1. Design finding correction mappings

The builder disposition for every finding is **DESIGN CORRECTION PROPOSED — PENDING INDEPENDENT RE-VERIFICATION**.
No finding is closed. The full twelve-field matrices are in design §31.

| Finding | Class | Core Revision 1 defect | Revision 2 correction (design §) | Discriminating tests (design §28.6) | Empirical prerequisites |
|---|---|---|---|---|---|
| D4-46-SD-IR-01 | BLOCKING | The guest could not distinguish a medium attached before settlement from one after it; no terminal record; phase ownership incomplete | Two-medium activation with epoch preimages committed in LAUNCHED and released only after durable EPOCH-COMMITTED; launch states L0–L12 with LAUNCH-TERMINAL; guest guard G1–G9 with OS lock and durable create-new claims; bounded guest freshness (§13) | TM-P02, P03, N02, N27–N30, N32, N53 | E-8, E-10, E-14, E-15 |
| D4-46-SD-IR-02 | BLOCKING | A persistent marker gave no live exclusion; recovery could not prove finality; name/path/time attribution | OS exclusive executor lock outside the workspace; durable open-transition state from the journal; delegates authenticated by per-effect secrets; finality rule for process- and job-bound effects; recovery under fresh authority naming the original by chain; WMI creation tag and nonce paths (§9, §11.4, §12) | TM-N20, N21, N42, N43, N51, N52, N57, N58, P11 | E-1, E-2, E-3, E-9 |
| D4-46-SD-IR-03 | BLOCKING | No canonical A; withdrawal bounded only at VM lines; incomplete inventory; batch-level resource check | Canonical A (`a_format=1`) recomputed field by field; derived fields bound by records; inventory EI-01 to EI-51 and EG-01 to EG-05; commitment sequence C1–C10 with a 30-s initiation deadline and ABANDONED; freshness F1–F9 with proposed numbers; fresh resource observation per storage-increasing effect and cumulative bounds (§10, §11, §27.4) | TM-N06, N07, N38, N39, N56 | E-11, E-12, E-17 |
| D4-46-SD-IR-04 | BLOCKING | Successor provision could not consume a schedule; supplied digests could not detect omission; final closeout destroyed its own inputs | The journal's scope records as the single scope index; owner head pins as the completeness boundary; genesis before workspace state; derived predecessor population equal to the owner's `closures=`; six closure statuses; final closeout F1–F11 with handoff to a destination continuation and a survivor; `workspace.id` removed last (§5, §8, §18, §19) | TM-P01, P08, P09, N47–N50, N54 | E-5, E-6, E-7 |
| D4-46-SD-IR-05 | BLOCKING | Custody checked only once; unresolved dispositions unbound; manifest incomplete; indirect effects observed afterwards | Nine completeness concepts; entire-population custody manifest; adjacent targeted custody re-verification ≤ 30 s before each source removal; exact acknowledgement blocks; plan v3 grammar with enumerated indirect effects and refusal of unsupported ones (§15–§17) | TM-P06, P07, N15, N37, N56 | E-7, E-18 |
| D4-46-SD-IR-06 | MAJOR | Complete unacknowledged records ambiguous; rename durability assumed; mirrors diverge; correction ungrammared | GJ1 single-writer hash-chained segmented journal; commitment by bytes; complete-but-unacknowledged semantics; durability table by failure class; torn, lost-prefix, lost-tail and conflict handling; projections non-authoritative; two-step owner-adopted correction with closed enumerations (§8) | TM-N41, N44, N45, N55, P13 | E-5, E-6 |
| D4-46-SD-IR-07 | MAJOR | No guest-verifiable receipt association; incomplete schemas; v1 schedule contradiction | Canonical encoding (§7); legacy refused for operative use; provision shape `schedule=none-provision`; catalog R1–R18 (§20); 20 positive vectors with computed SHA-256 and 32 negative vectors (§21); exact receipt bytes on the launch medium verified by the guest against its own identity (§14) | TM-N03, N04, N09, N46, C05, C06 | E-15 |

---

## 2. Original-to-revised contract mapping

| Revision 1 contract | Revision 2 | Change |
|---|---|---|
| R1 record (`record_format` 2) | R1 `record_format=3` (§20.1) | Adds `history`, `history_head`, `closures`, `prior`, `vm`, `bios`, `machine`, `receipt`, `freshness`, `recovers`, `adopts_correction`, `after`, `plan`, `final_receipt`; shapes per stage |
| R2 schedule v2 with predecessors and receipt | R2 `schedule_format=3`, record stage only, guest name only (§20.2) | Predecessors move to the journal and `closures=`; receipt moves to the record |
| R3 host ledger (PowerShell and Java writers) | R3 GJ1 journal, Java single writer (§8, §20.3) | Hash chain, sequence, segments, commitment by bytes |
| R4 `vm-ids.txt` authority | R4 projection only; IDENTITY records authoritative | DI-1 |
| R5 admission v2 | R5 claims, OUTCOME, STATUS v3 (§20.6) | Claims precede every effect |
| R6 medium v2 (single per-launch medium) | R6 launch medium + R6b activation medium (§20.7) | Two media; preimage activation |
| R7 export directory + POPULATION | R7 custody manifest (§20.8) | Entire population, every export attempt |
| R8 receipt v2 (`unresolved=` keyword) | R8 `receipt_format=3` with `obligation` and `ack` (§20.9) | Exact acknowledgement binding |
| R9 plan v2 and cleanup ledger | R9 `plan_format=3`; execution recorded in the journal (§20.10) | Indirect effects; no separate ledger |
| R10 SCOPE-CLOSURE | R10 closure document + SCOPE-CLOSED record (§20.11) | Revisions and supersession |
| `TRANSITION.lock` (workspace marker) | OS executor lock (no content) + open-transition state from the journal (§9) | Live and durable separated |
| — | R11 final survivor, R12 correction records, R13 enrolment receipt v2, R14 A, R15 OBS1, R16 TPLAN, R17 delegation stdin, R18 `workspace.id` v2 | New |
| States S00–S24, P1–P2 | Derived states H0–H1, S-*, P-*, F-*, X-*, Q (§22.1) | Recomputed from journal records |
| Transitions T01–T20 | T01–T21 (§22.2) | New numbering, cross-referenced to records and invariants (§22.3) |
| I-1 to I-8 | Preserved (§24.1) | Bases and enforcement updated |
| DI-1 to DI-11 | Revised; DI-12 to DI-19 added (§24.2) | — |
| Diagrams A–H | Revised; I–L added (§25) | — |
| 28 scenarios | Reassessed; 23 counterexamples added (scenarios 29–51) (§26) | — |
| 48 test rows | 43 revised, 5 replaced; 92 rows total (§28) | — |
| SD-DEC-01 to 14 | Mapped to D4-46W–AH; RD-01 to RD-14 proposals (§30) | — |

---

## 3. Owner decision incorporation (D4-46W–AH)

| Decision | Incorporation |
|---|---|
| W — accept Assignment 4; withhold design acceptance | Revision 2 headed PROPOSED; findings remain OPEN |
| X — closed scopes, one discoverable authoritative history, complete validation before successor effect, no adoption, continuing custody, single scope index from existing mechanisms | §5, §8, §18 (journal as scope index; pins; derived predecessors) |
| Y — evaluate A and B; recommend one | §13.1: Alternative A recommended (RD-01) |
| Z — reconfirmation, finite deadline, no new effect after expiry/withdrawal/indeterminate/failure; numbers proposed; 2 h not approved | §10.4 F1–F9; §13.6 guest bound; RD-02 to RD-04 |
| AA — retain-source default; exact acknowledgement; retire local exports and media only after continuing custody | §16.3, §16.4, §17.3 |
| AB — no Linux checkpoints; Saved resume prohibited; unexpected Saved refuses; discard deferred | §13.7, §17.6, §27.7 |
| AC — separate provision-only retirement; positive attribution; ambiguous preserved; prerequisite before live Model A | §12.5, §12.6 |
| AD — bind receipt and VM/machine into recording authority before issuance; verify at host, guest, export; preserve bytes | §14.3, §14.4 |
| AE — final closeout and journal recovery specs; `workspace.id` policy recommended | §8, §12, §19; RD-07, RD-09, RD-10 |
| AF — one coordinated implementation assignment | §29 |
| AG — this assignment | This revision |
| AH — focused re-verification next; Assignment 6 on hold | Not begun |

## 4. Deferred and pending decisions

Pending owner decisions (none approved): RD-01 activation; RD-02 freshness numbers; RD-03 admission margin; RD-04 effect
limits; RD-05 live exclusion; RD-06 recovery ownership; RD-07 `workspace.id`; RD-08 custody; RD-09 journal; RD-10
survivor; RD-11 cumulative bounds; RD-12 scope index; RD-13 attribution; RD-14 stages and operations.

Deferred or refused: Saved-state discard (deferred); Git-backed durability (refused); general cross-generation
continuation (deferred, D4-45D); Model C (not ready); clone and stalled-copy calibration (deferred).

## 5. Acceptance-test mapping

See design §28.2 for the disposition of all 48 Revision 1 rows and §28.6 for the finding → test mapping. Summary: 16
positive, 58 negative, 7 contract, 1 hosted, 10 operational rows. Rows marked **D** are discriminating: they would fail
against Revision 1. No test was implemented or executed.

## 6. Remaining empirical prerequisites

E-1 to E-18 (design §32.2): lock release; delegate isolation; Hyper-V job finality; host boot controls; flush
durability; namespace durability; destination identity and custody; guest clock and uptime; WMI tag atomicity; medium
admission; host clocks; timings and owner-channel latency; read-only mount side effects; guest boot identity; SMBIOS
UUID representation; secure credential access; resource drift; checkpoint-free feasibility. **None was observed. No
operational credit is taken.** Each has a fail-closed consequence if not established.

## 7. Completion checklist (builder self-assessment; not independent acceptance)

Status at Commit B. C41–C46 depend on publication and the external report; their final values are recorded in the
external completion report.

| # | Criterion | Result | Evidence |
|---|---|---|---|
| C01 | Starting baselines verified | PASS | HEAD `bbbf209` on `phase-4-gate-b-feasibility`; `origin/phase-4` `b2cbd58`; `d36e324`, `cb6faed`, `f87ff5fb` present; divergent local `main`/`phase-4` untouched |
| C02 | D4-46W–AH recorded | PASS | Decisions register, Commit A |
| C03 | Assignment 4 report byte-exact | PASS | Committed blob `9907758a`, 61,561 bytes, SHA-256 `934a00e1…904c0a8`; `-text` attribute |
| C04 | Commission preserved | PASS | Commission document, Commit A, with a preservation note on the segmented receipt |
| C05 | Earlier reports and governing materials preserved | PASS | No change outside the eight files |
| C06 | Activation alternatives evaluated; one recommended | PASS | Design §13.1 |
| C07 | Attach-before-settle resolved | PASS | §13.3 |
| C08 | Replay, terminal, guest freshness, phase ownership | PASS | §13.4–§13.7 |
| C09 | Live exclusion vs durable history | PASS | §9.1–§9.2 |
| C10 | Delegation and unique recovery ownership | PASS | §9.3, §12.3–§12.4 |
| C11 | Outstanding task finality | PASS | §11.4 |
| C12 | Positive attribution, ambiguous refusal | PASS | §12.5–§12.6 (E-9 stated) |
| C13 | Canonical A and derivations | PASS | §10.1–§10.3, §20.5, V-05 |
| C14 | Effect inventory and initiation commitment | PASS | §11.1–§11.3 |
| C15 | Finite freshness including the final tail | PASS | §10.4 (numbers proposed, not approved) |
| C16 | Adjacent resources and cumulative bounds | PASS | §11.6, §27.4 |
| C17 | Scope history and predecessor population | PASS | §18.1–§18.4 |
| C18 | Successor validated before first effect | PASS | §18.6 |
| C19 | Closure vs retirement settlement | PASS | §18.5 |
| C20 | Final survivor and ordering | PASS | §19 |
| C21 | Entire-population manifest; adverse retries | PASS | §15 |
| C22 | Continuing custody | PASS | §16.3 (single-failure model stated) |
| C23 | Acknowledgement and direct/indirect effects | PASS | §16.4, §17 |
| C24 | One journal; commit and recovery semantics | PASS | §8, §12 |
| C25 | Durability vs empirical assumptions | PASS | §8.6, §32.2 |
| C26 | Additive correction; missing/torn refusal | PASS | §8.7, §8.10 |
| C27 | Record grammar and vectors | PASS | §20, §21 (digests verified over the shown bytes) |
| C28 | Guest-verifiable receipt association | PASS | §14.3–§14.4 |
| C29 | Lifecycle and transition table | PASS | §22 |
| C30 | Trace A | PASS | §23.1 (23 steps plus 14a) |
| C31 | Trace B | PASS | §23.2 |
| C32 | Interruption branches | PASS | §23.3 (10 types × 2 traces) |
| C33 | Invariants, diagrams, scenarios | PASS | §24–§26 |
| C34 | 48 rows reassessed; discriminating coverage | PASS | §28 |
| C35 | Seven findings mapped | PASS | §31, this §1 |
| C36 | Fourteen SD decisions reassessed | PASS | §30.1 |
| C37 | Packages and regression scope | PASS | §29 |
| C38 | Governing requirements and limits preserved | PASS | §27, §32.1 |
| C39 | Empirical prerequisites without credit | PASS | §32.2 |
| C40 | Register unchanged; findings unclosed | PASS | 43 / 16 / 0 (59); seven design findings OPEN |
| C41–C46 | Publication, report and process criteria | Recorded in the external completion report | — |
