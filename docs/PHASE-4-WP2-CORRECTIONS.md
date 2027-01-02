# Phase 4 WP2 (People): independent review findings and builder responses

Independent findings are the reviewer's. Their text is copied verbatim from the review and is never edited. Builder responses, evidence and fix identities stand separately. Only the owner closes a
finding, after independent confirmation; a builder response does not.

## Assignment 111: consolidated independent WP2 implementation review

| | |
|---|---|
| Report | `D4-46-Assignment-111-Consolidated-Independent-WP2-People-Implementation-Review.md` (15,147 bytes, SHA-256 `d2a3a7e7f50183d527c6551c79aa607741472369e5665f4ed1ac306e65f6bd98`) |
| Reviewed executable | `205aa6065d6f8bdfe5a7146f3d29564f5ebfda90` |
| Verdict | **CORRECTIONS REQUIRED — MATERIAL WP2 DEFECT**, accepted by the owner (D4-46 Assignment 112, 2027-01-01) |
| Released | One bounded correction of 111-01 and 111-02 with the directly related error handling (Assignment 112) |
| Gate affected | Acceptance of WP2. Both findings block it. WP1 and C1 to C14 are not affected |

### Finding 111-01 (verbatim)

> ### 111-01 — MAJOR • A valid preferred-Name change can disappear
>
> P-001 and Plan §4.2 make the selected Name a particular row. PersonService.addName (235–240) holds the Person FOR SHARE. Two editors can both read the same max(sequence_number) + 1 in PersonRepository (109, 196) before either commits. V0026 permits both inserts. Ordering ties by creation time and UUID preserves list order but does not make the numbers unique.
>
> Take two such Names with identical wording and different provenance or types. Prefer the first, then select the second at the current Person version. PersonService.preferredChange (164–178) distinguishes identical wording only by sequence. Both strings now match. FieldChange.changed is false and update (179 onward) returns the old Person before changing display_name_id, advancing its version or recording history. The UI can report normal completion while the wrong source remains preferred. The same sequence-only history labels also make these Names ambiguous. PeopleLockOrderIT.namesAddedAtOnceAreAllKept tests distinct wording and stable ordering, missing this case.
>
> **Minimum closure.** Decide preference equality by Name identity and distinguish same-wording, same-sequence rows in the Person's history. A stable row reference suffices without changing W8 or requiring a unique sequence. Force the shared maximum schedule with two same-wording Names, verify selection in both directions by persisted ID, attribution, version and history, and preserve a true same-ID no-op and stale-save refusal.

**Status: CLOSED** (owner, D4-46 Assignment 114, 2027-01-01, on the Assignment 113 independent confirmation), corrected at `eeac1ba`. *Earlier status:* **OPEN.** Corrected by the builder; independent confirmation and owner disposition pending.

**Builder response (D4-46 Assignment 112).** Agreed.
- *Cause.* Whether the preference changed was decided from the text written into the history, not from the chosen row.
- *Correction* (`PersonService`, `PersonName`). `update` leaves the Person as it is only if the identity of the preferred Name row is the same and no other value changed. The history text no longer
  decides anything.
- *History.* A Name is called by its wording, as before. If the Person has another Name with the same wording, its row is added, as in `Mary Example (Name 2 [n1cff5618e551])`. Entries about a Name
  itself begin with the same label, so they show which source and type the row has. The label is the place in the list and the last 12 digits of the row's UUID. The whole UUID cannot be
  used: the accepted history filter withholds, from Editors and Viewers, every value with a UUID that names no object of its own.
- *Not changed.* Places in the list may still coincide. No uniqueness rule, lock or migration was added.

| Closure requirement | Test |
|---|---|
| Shared maximum with two Names of one wording; selection in both directions by stored row; attribution, version, history; same-row no-op; stale save; Names and provenance kept | `PeopleLockOrderIT.p001_twoNamesWithOneWordingAndOnePlaceAreToldApartByTheirRows` |
| The same through the browser | `PeopleWebIT.p001_thePreferredNameIsTheRowThatWasChosen` |

### Finding 111-02 (verbatim)

> ### 111-02 — MAJOR • An Editor can receive restricted rejection details
>
> Plan §6 and policy S reserve restricted proposal contents to Administrators. PeopleAuthorizationIT already treats a restricted decision between visible Persons as a supported negative fixture. Normal list, get, reject and history checks hide it. The write path bypasses that visibility decision.
>
> PeopleController.openIdentity (300) reaches PersonIdentityService.open for both proposal and direct resolution. ofPair retrieves all decisions. Lines 162–173 use those rows without the visibility filter. An open hidden row produces an explicit already-open response. More seriously, if the only prior row is a restricted rejection and the Editor supplies no rationale, rejected (around 191) returns the deciding user's label, date and potentially the entire private closing rationale. WebAdvice.rule renders that exception text. This is direct disclosure of stored fields, beyond the disclosed existence signal. It requires no hidden identifier.
>
> WP5 owns the restriction-setting workflow, deferred invariant and full traversal suite. No ordinary WP2 page creates this restricted state. That limits present exposure. It does not authorize returning restricted data from a WP2 service that already consumes such rows. The adopted direction to test hidden objects from the start and the existing restricted-pair fixture apply. D4-29 permits showing prior rejection only to an authorized reader.
>
> **Minimum closure.** Apply visibility before generating prior-decision messages on both entry paths. Preserve uniqueness and rationale enforcement for the full pair, including concurrent insert conflicts. Fail closed without identifying a hidden decision, actor, date or rationale. Do not make a hidden row writable or silently create a competing decision. Cover restricted PROPOSED, RESOLVED and REJECTED rows with two visible Persons, both pair orders, with and without rationale, at service and HTTP boundaries. Verify no disclosure or unauthorized change and retain authorized Administrator and visible D4-29 behavior. Full equivalence of future restriction workflows remains a WP5 obligation.

**Status: CLOSED** (owner, D4-46 Assignment 114, 2027-01-01, on the Assignment 113 independent confirmation), corrected at `eeac1ba`. *Earlier status:* **OPEN.** Corrected by the builder; independent confirmation and owner disposition pending.

**Builder response (D4-46 Assignment 112).** Agreed. A probe of the reviewed executable showed, besides the disclosure, that an Editor who gave a rationale stored a second decision beside the hidden rejection.
- *Correction* (`PersonIdentityService`, for `propose` and `decideSame`). All decisions about the pair are read, as before, but only visible ones are described. If one is hidden from the actor, the decision is refused
  with the general refusal of the access policy: "You do not have permission for this operation." (HTTP 403). It is the same for every state, entry, order and rationale.
- *Full pair.* The unique index and the rationale trigger are unchanged and still cover hidden rows.
- *While waiting.* The pair is read again if the insert met another decision, and after every insert. So a hidden decision that was made and closed meanwhile also leads to the refusal, and the new row is rolled back.
- *Administrators* see the decision and get the ordinary answers. A visible rejection is explained as D4-29 requires.

| Closure requirement | Test |
|---|---|
| Hidden PROPOSED, RESOLVED and REJECTED; both orders; both entries; with and without rationale; nothing disclosed, changed or added; Administrator | `PeopleAuthorizationIT.sec004_decidingAboutAPairDoesNotDiscloseItsRestrictedDecision` |
| The same over HTTP, with one identical page for every case; visible D4-29 | `PeopleWebIT.sec004_aRestrictedDecisionIsNotDisclosedOverHttp` |
| A pair with hidden and visible decisions | `PeopleAuthorizationIT.sec004_visibleDecisionsOfAPairThatHasAHiddenOne` |
| A hidden decision that arrives during the insert | `PeopleLockOrderIT.sec004_aHiddenDecisionThatArrivesMeanwhileIsNotDisclosed` |
| Visible D4-29 at service level | `PersonIdentityIT.aRejectedPairIsProposedAgainOnlyWithARationale_andTheRejectionStays` (unchanged) |

**What remains.** The refusal is not explained, but an Editor who may decide about other pairs can conclude that something stands in the way of this one. The finding distinguishes that signal from the disclosure; its
removal belongs to WP5. Until then only an Administrator can decide about such a pair.

### Related error handling (verbatim, from "Locking, errors and future privileges")

> Concurrent same-pair inserts can and do wait at the partial unique index despite compatible Person locks. PeopleLockOrderIT exercises this and competing transitions. Triggers validate without adding reverse row locks. Two requests seeing an already committed rejection without rationale normally fail in the service. A rejection becoming visible after precheck can instead invoke the after-insert trigger. Integrity is preserved by rollback. The generic error loses the intended explanation. Treat as a bounded error-handling issue alongside 111-02, translating that specific refusal safely while preserving unrelated errors. No separate blocker or new concurrency design.

**Builder response (D4-46 Assignment 112).** `IdentityProposalRepository.insert` recognises this one refusal by its SQLSTATE and by the trigger function that raised it. The service then reads the pair once more in a new
transaction. The rejection is final, so this always ends in a refusal: with the explanation of D4-29 if the rejection is visible, otherwise with the general one. Every other error passes unchanged and is not repeated.

| Case | Test |
|---|---|
| Visible rejection during the insert, without and with a rationale, both entries | `PeopleLockOrderIT.d429_aRejectionThatArrivesMeanwhileIsExplained` |
| Another error with the same SQLSTATE and similar words | `PeopleLockOrderIT.anUnrelatedErrorOfTheInsertIsNotTranslated` |

### Evidence

- *Original defects.* The eight new tests were run on an isolated copy of `205aa60`. Seven fail there. `anUnrelatedErrorOfTheInsertIsNotTranslated` passes on both, as it should: it guards against translating too much.
- *Regression.* See `PHASE-4-COMPLETION.md`, WP2, Assignment 112.

## Assignment 113: focused independent confirmation

| | |
|---|---|
| Report | `D4-46-Assignment-113-Focused-Independent-WP2-Correction-Confirmation.md` (8,502 bytes, SHA-256 `b4bf07574e7ff66b82132f6b25340ca28cc00cdf821b0fa100420887fc1d0e59`) |
| Confirmed executable | `eeac1ba2235105b4fd03d08fe866ab73f533ae3a` |
| Verdict | **ACCEPT — READY FOR OWNER WP2 DEVELOPMENT ACCEPTANCE CONSIDERATION**, accepted by the owner (D4-46 Assignment 114, 2027-01-01) |
| New findings | None |

Dispositions, retained limits and the acceptance of WP2: [`PHASE-4-DECISIONS.md`](PHASE-4-DECISIONS.md), Assignment 114.
