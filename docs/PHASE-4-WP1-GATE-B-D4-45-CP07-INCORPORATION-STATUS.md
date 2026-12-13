# Phase 4 WP1 Gate B — D4-45 CP-07 governing incorporation of Revision 5: STOPPED BEFORE PUBLICATION

**Status: NOT INCORPORATED — STOPPED UNDER D4-45 §38 AND §53. Owner direction requested.**
- No governing commit was created and nothing was published to `phase-4`.
- No worktree remains.
- `phase-4` is unchanged at `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`.
- The local `main` divergence and the local `phase-4` branch (at `776af97`, behind `origin/phase-4`) are untouched.
- AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD.

**Distinctions (§41).**
- **Owner-approved incorporation:** authorized by D4-45I.
- **Actual publication:** not performed.
- **Subsequent independent verification:** not applicable.

## 1. Verifications performed (§38, §41 "Before publication")

| Check | Result |
|---|---|
| Approved proposal identity | `git show 86b77f9:docs/PHASE-4-WP1-GATE-B-PROPOSED-GOVERNING-AMENDMENTS.md` is 43,197 bytes with SHA-256 `024fcafc5fefe0dce65184e382f55a41206466a4e38702a9fc94be77524591a6`. The working-tree copy on the feasibility branch is identical. Revision 5 bytes and provenance are preserved unchanged. |
| Intended governing branch | `phase-4`; `origin/phase-4` = `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` (D4-41G administrative transcription). This equals the starting identity D4-45 names, so there was no material change. |
| Governing target documents on `phase-4` | Contract `docs/PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md` (136,200 bytes, last changed `5cfb0b4`). Plan `docs/PHASE-4-WP1-GATE-B-PLAN.md` (64,543 bytes, last changed `709da2c`). Both are byte-identical on the feasibility branch. **`docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md` does not exist on `phase-4`** (it exists only on the feasibility branch). |

## 2. Why incorporation stopped

D4-45 §38: "If … the incorporation requires substantive interpretation beyond the approved proposal, stop and report
the discrepancy." §53: "A required governing amendment exceeds the approved Revision 5 scope."

Revision 5 gives an **exact target and complete text** for only some items. Every other item would require the builder to choose
the governing location or wording. The full incorporation also cannot be completed without creating a governing document
that Revision 5 assumes already exists. The builder therefore did not publish any part: a partial incorporation would
itself be an unapproved interpretation of how the approved set is split.

## 3. Traceability and the discrepancy for each provision

| Revision 5 provision | Governing target named by Revision 5 | Exact insertion point and complete text? | Disposition |
|---|---|---|---|
| A | `phase-4` register | Executed at `59a1bb4` (D4-41G) | Already done; nothing to incorporate |
| B-1 versioned process identity | Contract §5.3 "P1 hypothesis" paragraph (replace); heading also cites §5.1 and the §5.4 token fields | §5.3 replacement exact. **§5.4 is not covered:** contract line 309 still defines `effect_owner_started_at` as the OS start "in a representation that round-trips exactly per P1". B-1 makes that field attribution-only and introduces a versioned identity, but gives no §5.1/§5.4 field name or wording. | **Discrepancy:** a consistent incorporation needs §5.1/§5.4 wording that is not approved |
| B-2 Linux observation context | Contract §5.3 | Text exact; **no insertion point** | Discrepancy: placement |
| B-3 Windows observation (substantive) | Contract §5.3, new paragraph immediately after the P1 paragraph as replaced by B-1 | Yes | Incorporable, but depends on B-1 |
| B-3 readiness annotation (§40 exact text) | None named (it follows the implementation note, which is not proposed text) | Text exact; **no governing target** | Discrepancy: belongs to readiness records; the readiness inventory is absent on `phase-4` |
| B-4 legacy tokens | Contract §5.4, §7 | Text exact; **no insertion point**; the referenced procedure does not exist on `phase-4` | Discrepancy: placement |
| B-5 migration admission | Contract §7.1 E-3/E-5, §7.4, §9.2; Proof 1 (e), (h), (o) | Two quoted texts; **no insertion point** among four sections | Discrepancy: placement |
| B-6 connection loss and fence | Contract §7.4 ("Add to §7.4") | Text exact; position within §7.4 unspecified (appending is the natural reading) | Incorporable |
| B-7 | — | DEFERRED | Not incorporated; deferment preserved |
| B-8 legacy executable identities | AU-6; Proof 1 (a), (k) | Text exact; **no target document**: AU-6 is in plan §10, the legacy executables are in contract §7.7 | Discrepancy: target document |
| C applicability paragraph (§40 exact text) | None named (it replaces Revision 4's "C applicability notes", which were not proposed text) | Text exact; **no governing target** | Discrepancy: placement or status |
| C-1 | Plan §7, replace "Dependency stops." | Yes | Incorporable |
| C-2 | Plan §4.6, append | Yes | Incorporable |
| C-3 | Plan §5.7 Proof 2 case (g) row and its Windows note, replace the Windows part | Yes; the extent of "the Windows part" of a table row needs care, but it is determinable | Incorporable |
| C-4 | Plan §10, append | Yes | Incorporable |
| D items 1–8 (item 8 is the §40 exact text) | `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md`, a new section before "Remaining obligations" | Text exact; **the target document does not exist on `phase-4`** | **Discrepancy:** creating or transcribing a governing readiness inventory is not approved |

The preservation conditions (§39) are not at risk from the incorporable items. They were checked against the incorporable
text:
- B-7 deferral;
- D-8 outstanding;
- separate persistent and formal obligations;
- AU-9;
- AU-7;
- OD-R5 (C-3 keeps "applies only as approved to Windows Proof 2(b)");
- OD-R10;
- AU-5;
- conservative refusal;
- nonoperative legacy reconciliation (B-4 not incorporated).

## 4. Owner decisions that would let CP-07 complete

1. **Scope.** Either incorporate only the exact-target items now (B-3 substantive, B-6, C-1–C-4, and B-1's §5.3 replacement if item 2 is settled), or wait for all items.
2. **B-1 consistency.** Approve §5.1/§5.4 wording (a versioned identity field such as `effect_owner_process_id`, with `effect_owner_started_at` made attribution-only), or direct that the §5.3 replacement alone is incorporated, with the §5.4 inconsistency recorded in contract §16 ("Consistency updates for later").
3. **Placement of B-2, B-4, B-5 and B-8.** Name the section, and the document for B-8.
4. **Readiness texts.** For the D section, the B-3 annotation and the C applicability paragraph, choose one:
   - authorize creating `docs/PHASE-4-WP1-GATE-B-READINESS-INVENTORY.md` on `phase-4` (new, containing only the approved D section and the annotations);
   - or authorize transcription of the feasibility branch's inventory;
   - or place D in plan §10.

The builder can then perform the incorporation as one documentation-only commit, using an isolated worktree and an
ordinary non-force push to `phase-4`, without further interpretation.
