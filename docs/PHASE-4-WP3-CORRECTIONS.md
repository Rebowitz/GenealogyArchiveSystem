# Phase 4 WP3 (Places): independent review findings and builder responses

Independent findings are the reviewer's. Their text is copied verbatim from the review and is never edited. Builder responses, evidence and fix identities stand separately. Only the owner closes a
finding, after independent confirmation; a builder response does not.

## Assignment 115: consolidated independent WP3 implementation review

| | |
|---|---|
| Report | `D4-46-Assignment-115-Consolidated-Independent-WP3-Places-Implementation-Review.md` (16,371 bytes, SHA-256 `281fd5c8f0f76ee858ba2b7311d651748f24999e52926d312e435ac2963251f2`) |
| Reviewed executable | `61af12e16521281500ddd387f932feaeb0209c47` |
| Verdict | **CORRECTIONS REQUIRED — MATERIAL WP3 DEFECT**, accepted by the owner (D4-46 Assignment 116, 2027-01-02) |
| Released | One bounded correction of 115-01, 115-02 and 115-03 with their direct dependencies (Assignment 116) |
| Gate affected | Acceptance of WP3. All three findings block it. WP1, WP2 and C1 to C14 are not affected |

### Finding 115-01 (verbatim)

> ## 115-01 — MAJOR, blocks WP3 | Restricted provenance can be replaced and its identifiers returned
>
> D4-16 leaves a Place unrestricted. It does not make the Record behind a visible assertion accessible. Under ADR-0011 §8 a Citation of a restricted Record is also hidden.
>
> **Write path.** An Administrator records a restricted source on a Name or jurisdiction link. An Editor sees an empty source field. placeFragments.html uses peopleFragments.html lines 36–39, which still provide editable Record and Citation inputs. Enter a different visible Record in the apparently empty field and save with the current version. PlacesController.correctName and the link correction route (212, 275) reach PlaceService.checked and JurisdictionService.correct. Provenances.resolve (roughly 34–62) initially keeps the hidden Record but assigns the supplied visible ID over it. A supplied visible Citation similarly wins before the hidden fallback. The update and history commit normally. The Editor has displaced evidence they could not see. A blank submission alone preserves it. The problem requires neither guessing the hidden ID nor a concurrent writer.
>
> **Read path.** PlaceService.names (150) returns the raw PlaceName beside the filtered ProvenanceView. JurisdictionService returns raw links through LinkView, get and cycle steps (91, 111, 131). Their nested provenance exposes Record or Citation UUIDs to a service caller. PlacesAuthorizationIT checks only the filtered projection at 141–143 and actually reads the hidden Record ID from both Editor correction results at 176–179. The existing rendered-page checks support HTML redaction. No browser disclosure of these UUIDs or real-archive incident is claimed.
>
> **Closure.** Preserve each inaccessible slot on an otherwise permitted correction, including nonblank replacement attempts, without identifying the hidden target. Avoid silently reporting a replacement as saved. Keep raw persistence references internal. Check complete actor-facing results, including nested rows, both link directions, cycles, direct reads and mutation returns. Use independent privileged readback for preservation. Exercise blank and visible replacements for both slots on both owners through service and HTTP, including mixed visibility, normal Editor changes, authorized Administrator replacement, stale saves and unchanged history on refusal. Retain hidden/absent lookup equivalence. Limit shared-helper regression checks to affected callers. WP5 propagation is separate.

**Status: OPEN.** Corrected by the builder; independent confirmation and owner disposition pending.

**Builder response (D4-46 Assignment 116).** Agreed, for writing and for reading.
- *Writing* (`Provenances.correct`, used by `PlaceService.correctName` and `JurisdictionService.correct`). For each slot by itself: if the stored Record or Citation is withheld from the actor, an empty field keeps it. Any
  entry in its place is refused with the general refusal of the access policy, "You do not have permission for this operation." (HTTP 403). The refusal comes before anything is looked up, so it is the same for a visible,
  a hidden and a nonexistent ID. Nothing is stored. The other slot stays correctable, and its change does not touch the withheld one. Administrators see both and replace them as before.
- *Waiting.* A link is read again after its Places are locked. The correction is now also refused as a conflict if the link changed between the two reads. Before, a guessed version number could erase a
  restricted source that was entered meanwhile. Names were not affected: they are read once.
- *Reading.* `PlaceName` and `JurisdictionLink`, which every result contains, no longer have the stored references. Only the repositories' `StoredName` and `StoredLink` have them, and the services turn these into a
  `ProvenanceView` for one reader. So names, links in both directions, single links, cycle steps and the results of changes cannot hold them.
- *Not changed.* Locks, SQL, migrations, the lookup of hidden and absent IDs, and People.

| Closure requirement | Test |
|---|---|
| Both owners, both slots, withheld alone, together and beside a visible one; empty fields; visible, hidden, absent and malformed entries with one answer; no change and no history entry; stale save; Administrator; ordinary Editor; read back by SQL | `PlacesAuthorizationIT.sec007_aWithheldReferenceIsNeitherErasedNorReplacedByAnEditor` |
| Complete results of every read and change for Viewer and Editor, with both directions, cycles and history | `PlacesAuthorizationIT.sec007_noResultHoldsAWithheldReference` |
| No return type of the three Place services can hold stored references | `PlacesResultTypesTest.sec007_noServiceOfPlacesReturnsStoredReferences` |
| The same through the browser | `PlacesWebIT.sec007_aWithheldReferenceSurvivesTheEditorsForm` |
| A source that becomes restricted while the correction waits | `PlacesLockOrderIT.aSourceThatIsWithheldMeanwhileIsNotErased` |
| Hidden and absent IDs in an empty slot are answered alike | `PlacesAuthorizationIT.sec007_aRestrictedRecordCannotBeNamedOrLostByAnEditor` (kept) |

**What remains.** The refusal tells an Editor that something is withheld in that field, not what. An Administrator who lifts a restriction while an Editor has the form open makes the reference visible; the Editor's
empty field then removes it, as with any visible one, and the history keeps it. **The same deficiency exists in accepted People code** (Names and relationships). It was confirmed and not changed: GAS-P4-048 in `issues.md`.

### Finding 115-02 (verbatim)

> ## 115-02 — MAJOR, blocks WP3 | Exhaustion can assert an unsupported cycle
>
> JurisdictionCycles.search filters by structural reachability before intersecting dates. walk (81–105) returns incomplete after 20,000 steps even if it has recorded no cycle. place.html (11–19) shows the section unless the result is both empty and complete. Its unconditional statement that the Place would lie within itself and its “There may be more” message therefore assert a result that was never found.
>
> A small discriminating example uses 15 successive hops, two parallel links per hop, each confirmed to start in 1900. The sole return link ends in confirmed 1800. All nodes pass the structural filter. Every return fails the period intersection, but there are 32,768 forward paths. The step budget expires with zero matches. The existing five-by-five control exercises the 20-result limit with actual matches only.
>
> **Closure.** Distinguish incomplete with zero matches from positive partial results and complete absence. Show uncertainty alone in the first case. Verify the service and rendered page for all three plus complete positive results. The read-time approach and both limits are proportionate. Keep the search bounded for deep paths too, since recursive frames are not themselves protected by a step counter. No stack failure was observed. No inferred edge or stored assertion needs changing.

**Status: OPEN.** Corrected by the builder; independent confirmation and owner disposition pending.

**Builder response (D4-46 Assignment 116).** Agreed. The service already told the two facts apart; the page did not.
- *Page* (`place.html`). "For attention", with its statement that the Place would lie within itself, appears only if a cycle was found. An incomplete search without one has a section of its own, "Not fully checked": whether
  a way leads back is not known. A cycle found by an incomplete search is shown with "There may be more". A complete search without a cycle shows nothing, as before.
- *Depth* (`JurisdictionCycles`). One way is followed for at most 200 links, which also bounds the recursion. A longer way ends only itself and makes the search incomplete; shorter cycles are still found.
- *Not changed.* The limits of 20 cycles and 20,000 steps, the comparison of periods, and that nothing is stored, inferred or refused.

| Result | Service | Page |
|---|---|---|
| Complete, none | `JurisdictionCyclesIT.aSearchThatEndsWithoutFindingAnythingClaimsNothing` | `PlacesWebIT.whatTheSearchForCyclesFoundIsToldAsItIs` |
| Complete, found | the same | the same |
| Incomplete, none: 15 hops, two links each from 1900, return until 1800 | the same | the same |
| Incomplete, found | the same; `aSearchThatEndsAtItsLimitSaysSo` (kept) | the same |
| Deep ways: 200 links, 201 links, 20,000 links on a small stack, a short cycle beside a way that is too long | `JurisdictionCyclesTest` | |

Genuine cycles, conflicting links and uncertain periods: the other tests of `JurisdictionCyclesIT` and `PlacesWebIT.aCycleIsShownForAttentionAndNotRefused`, unchanged.

### Finding 115-03 (verbatim)

> ## 115-03 — MAJOR, blocks WP3 assurance | Isolation exception is broader than the two comments
>
> V0026 lines 7–8 really are the two historical comments. Its approved hash remains fd490a8cf0daf41bd1ff03a8cdcd33facf90b54cf6e3e44ff84da587157e8e74. There is no observed product incorporation of the control schema.
>
> OwnershipIsolationTest.c4_15_noProductFileCarriesOrNamesTheDevelopmentSchema uses a path suffix and removes two text tails ending in LF after containsOnlyOnce. Neither tail includes the SQL comment marker. It rejects an ordinary third occurrence but cannot tell whether a matched tail moved into executable SQL string content. A second file under a different src/main subtree ending in the same path can also receive its own exception. The independent corpus checksum protects the real migration and the other checks still reject development names and packaged control resources. Those safeguards do not make this particular source scan exclusive to the identified comments as Assignment 115 §7 requires.
>
> **Closure.** Scope the exception to the exact product path and immutable accepted bytes, or equivalently verify the exact two comment lines in place. Keep every other scan. Show acceptance of unchanged V0026 and rejection of a moved executable occurrence, extra token, lookalike path and control content. Use isolated control inputs, never edit the accepted migration.

**Status: OPEN.** Corrected by the builder; independent confirmation and owner disposition pending.

**Builder response (D4-46 Assignment 116).** Agreed. Only the test is changed; V0026 is not.
- The exception holds for exactly `src/main/resources/db/migration/V0026__people.sql` with exactly the approved bytes (SHA-256 `fd490a8c…7e8e74`). In it, lines 7 and 8 must be the two known comments, and only the
  number in these lines is excused. Every other check of the scan applies to this file too.
- The scan now takes the root of a source tree, so that the controls run it on copies.

| Control, on a copy | Test in `OwnershipIsolationTest` | Reviewed rule |
|---|---|---|
| V0026 unchanged: accepted | `c4_15_theAppliedPeopleMigrationIsAcceptedUnchanged` | accepted |
| One more mention of the number | `c4_15_anotherMentionOfTheNumberInThePeopleMigrationIsRejected` | rejected |
| One of the two texts moved into a statement | `c4_15_theNumberMovedIntoAStatementIsRejected` | **accepted** |
| The same file under a path with the same ending | `c4_15_aFileWithASimilarPathIsNotExcused` | **accepted** |
| The control schema as another migration, and appended to V0026 | `c4_15_theControlSchemaItselfIsRejected` | rejected |

### Evidence

- *Original defects.* The new tests were run on an isolated copy of `61af12e`, adapted only where that code lacks a type or a limit, and with its exception rule verbatim for 115-03. Eleven of the fifteen fail there,
  each on the defect. Four pass there, as they should: the three controls of 115-03 that the old rule already met, and the service part of 115-02, whose flags were right.
- *Regression.* See `PHASE-4-COMPLETION.md`, WP3, Assignment 116.
