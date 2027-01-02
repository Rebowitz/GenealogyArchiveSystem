# Phase 4 WP3 (Places): lock inventory and proposed runtime privileges

| | |
|---|---|
| Commission | D4-46 Assignment 114 §8 |
| Extends | [`PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md`](PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md) (V0001–V0025) and [`PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md`](PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md) (V0026). Their notation applies and their findings are unchanged |
| Examined | The source of the Place services, and the live catalog of V0001–V0027 on PostgreSQL 16 |
| Kind of evidence | Part 1: analysis, with the tests named. Part 2: a **proposal**; sufficiency and necessity were executed against a restricted role |
| Result | No cycle and no violation of the accepted order found. **The adopted OD-6 allocation is unchanged** |

## Part 1. Locks

### 1.1 Explicit locks

WP3 is the first user of the level **L2 (Place)**, which `LockSequence` already defined after L2 (Person). This is W13 of the clarifications (§5.5.3).

| Writer | Locks, in order | Then writes |
|---|---|---|
| Create a Place | Record Sh, if the first Name cites one | Own new rows |
| Correct a Place, choose the preferred Name, delete, restore | Place FU | Place |
| Delete a Name (may clear the preferred Name) | Place FU | Place, Name |
| Add, correct or restore a Name, interpret its dates | Record Sh, if one is entered; Place Sh | Dates (first, last), then Name |
| Create or correct a jurisdiction link | Record Sh, if one is entered; both Places Sh, in UUID order | Dates (from, to), then the link |
| Interpret a link's date, withdraw | Both Places Sh, in UUID order | Date, link |
| Place types and Place name types | None | One row |

Each ends with its history entry. No writer changes a Place's row after taking it only Sh, so there is no upgrade from Sh to FU. The
search for cycles of links only reads, after the links are stored; it locks nothing and decides nothing.
Tests: `PlacesLockOrderIT` (`lo1_w13_…`: sequence, UUID order and mode of each writer).

### 1.2 Foreign keys

V0027 adds 20, so the catalog now has 125. All refer to a key that never changes, and none has a cascading action.

| # | KS on | From | Held when it is taken | Can it wait |
|---|---|---|---|---|
| FK-14 | Place (3) | `place_name`, `jurisdiction_link` (2) | Place Sh or FU, or the own new Place | No. `place` is the one new parent table that is locked FU |
| FK-15 | Record (2) | `place_name`, `jurisdiction_link` | Record Sh. A reference that is kept unchanged is not checked again | No |
| FK-16 | Name (1) | `place.display_name_id`, with `place_id` | Place FU | No: Names are never locked FU |
| FK-17 | Historical Date (4) | `place_name` (2), `jurisdiction_link` (2) | The own new date, or a date already updated | No: dates are never locked FU |
| FK-18 | Citation (2), `place_type`, `place_name_type` | All three tables | Places | No: never locked FU, and a correction never changes the code |
| FK-19 | `app_user` (6) | All three tables | Any | No: as FK-7 |

The remark on Citations in the WP2 inventory (§1.2) holds here too.

### 1.3 Row updates without a lock of their own

| # | Row | Protection |
|---|---|---|
| RU-4 | Name, link | Changed only with its Places locked. Two holders of Sh can meet: the second waits for the first, then finds another version and is refused (`twoChangesOfOneRowHaveOneWinner`) |
| RU-5 | Historical Date | As RU-2: before its owner, first date before second, one owner only |
| RU-6 | Vocabulary rows | One row, then the history entry: terminal |

### 1.4 Unique keys

| # | Key | Who can contend | Finding |
|---|---|---|---|
| UK-16 | `friendly_number`, the primary keys, `(place_name_id, place_id)` | None | From a sequence, or new UUIDs |
| UK-17 | One owner per date column (4) | None | The date is the owner's own |
| UK-18 | Codes of the two vocabularies | Administrators | First write; terminal (`oneCodeOfAPlaceTypeHasOneWinner`) |

No unique key covers the content of a Name or a link: equal and contradictory ones coexist (A-010), so writers never arbitrate there.

### 1.5 Triggers

V0027 adds no trigger that reads, writes or locks another row: each only rejects a change of the row at hand. None is deferred.

### 1.6 Combination with the accepted order

Place writers enter at Record (or later) and never take a File, content, operation, session, Source, Repository or Person lock. No accepted
writer takes a Place, and no writer of WP2 or WP3 takes both a Person and a Place. The shared levels are Record (Sh on both sides) and the history
entry, and a Place writer that holds a Place waits for no lock of an earlier level. Mentions (WP4) will be the first to combine Person and Place; the order
Person before Place is fixed by the levels.

Races executed (`PlacesLockOrderIT`): opposite links with corrections of both Places; a Place or a Record deleted while a writer waits; two changes of one link
or Place; two Names at once; preferring and deleting one Name; one new code twice; relabelling a type in use; Places created side by side; People and Places with one Record.
Limits: as section 5 of the audit. It is an analysis; the tests sample schedules and do not prove the absence of every cycle.

## Part 2. Privileges that Places need with a separate runtime role

**PROPOSAL. NOT ADOPTED.** It matters only if durable ownership is activated. Today the ordinary product connects as the owner
of its schema and needs none of this. The candidate keeps the adopted allocation, so **Places cannot be used in the candidate** until
the owner decides.

```sql
GRANT SELECT, INSERT, UPDATE ON place, place_name, jurisdiction_link TO <runtime>;
GRANT UPDATE ON historical_date TO <runtime>;                      -- adopted: SELECT, INSERT; also in the proposal for People
GRANT INSERT, UPDATE ON place_type, place_name_type TO <runtime>;  -- adopted: SELECT
```

| Privilege | Needed for |
|---|---|
| UPDATE on `place` | Also for `FOR SHARE` and `FOR UPDATE` |
| UPDATE on `historical_date` | Correcting an expression; confirming or clearing a reading (HD-7). The same grant as for People; once is enough |
| INSERT, UPDATE on the two vocabularies | The Administrator's page (plan §7, item 8) |
| No DELETE, no TRUNCATE | Nothing of Places is ever removed; triggers refuse it too |
| `friendly_id_seq_place` | USAGE comes with the adopted `ALL SEQUENCES`, provided that it is granted after V0027 |

Evidence: `PlacesPrivilegesIT` gives a role of its own database the adopted allocation plus this proposal (without the one for People) and performs
every Places operation; it then withdraws each privilege in turn, and each time something is denied. `AdoptedGrantsTest` shows that what the product's
statements lack in the adopted allocation is exactly the two proposals. `AdoptedGrants` is unchanged.

Later decision for the owner, with activation: adopt, narrow or refuse the proposals for People and Places together. Mentions (WP4) will need their own.
