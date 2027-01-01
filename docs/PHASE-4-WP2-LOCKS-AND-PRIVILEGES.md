# Phase 4 WP2 (People): lock inventory and proposed runtime privileges

| | |
|---|---|
| Commission | D4-46 Assignment 110 §8 |
| Extends | [`PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md`](PHASE-4-WP1-IMPLICIT-LOCK-AUDIT.md) (V0001–V0025). Notation and section 2 of that audit apply here. Nothing in it is repeated or changed |
| Examined | The source of the People services, and the live catalog of V0001–V0026 on PostgreSQL 18 |
| Kind of evidence | Part 1: analysis, with the tests named. Part 2: a **proposal**; sufficiency and necessity were executed against a restricted role |
| Result | No cycle and no violation of the accepted order found. **The adopted OD-6 allocation is unchanged** |

## Part 1. Locks

### 1.1 Explicit locks

WP2 is the first user of two levels that `LockSequence` already defined: **L2 (Person)** and **L5 (identity proposal)**.

| Writer | Locks, in order | Then writes |
|---|---|---|
| Create a Person | Record Sh, if the first Name cites one | Own new rows |
| Correct a Person, choose the preferred Name, delete, restore | Person FU | Person |
| Delete a Name (may clear the preferred Name) | Person FU | Person, Name |
| Add, correct or restore a Name, interpret its dates (W8) | Record Sh, if one is entered; Person Sh | Dates (first, last), then Name |
| Create or correct a relationship (W7) | Record Sh, if one is entered; both Persons Sh, in UUID order | Dates (start, end), then the relationship |
| Interpret a relationship's date, withdraw | Both Persons Sh, in UUID order | Date, relationship |
| Propose, or decide the same (W6) | Both Persons Sh, in UUID order | The new proposal |
| Resolve, reject (W6) | Both Persons Sh, in UUID order; proposal FU | Proposal |
| Name types and relationship types | None | One row |

Each ends with its history entry. No writer changes a Person's row after taking it only Sh, so there is no upgrade from Sh to FU.
Since D4-46 Assignment 112 a new identity decision also reads the pair again, without a lock, after its insert. If the rationale trigger refused the insert, the writer
starts once more in a new transaction, with the same locks in the same order.
Tests: `PeopleLockOrderIT` (sequence, UUID order and modes of each writer; concurrent writers in opposite argument order).

### 1.2 Foreign keys

V0026 adds 27, so the catalog now has 105. All refer to a key that never changes, and none has a cascading action.

| # | KS on | From | Held when it is taken | Can it wait |
|---|---|---|---|---|
| FK-8 | Person (5) | `person_name`; `person_relationship` (2); `person_identity_proposal` (2) | Person Sh or FU, or the own new Person | No. `person` is the one new parent table that is locked FU |
| FK-9 | Record (2) | `person_name`, `person_relationship` | Record Sh. A reference that is kept unchanged is not checked again | No |
| FK-10 | Name (1) | `person.display_name_id`, with `person_id` | Person FU | No: Names are never locked FU |
| FK-11 | Historical Date (4) | `person_name` (2), `person_relationship` (2) | The own new date, or a date already updated | No: dates are never locked FU |
| FK-12 | Citation (2), `person_name_type`, `relationship_type`, `parentage_qualifier` | `person_name`, `person_relationship` | Persons | No: never locked FU, and a correction never changes the code |
| FK-13 | `app_user` (10) | All four tables | Any | No: as FK-7 |

A Citation is therefore not protected from being marked deleted at the same moment. The reference then points at a deleted, still
existing Citation, which is a valid state (a later deletion gives the same one).

### 1.3 Row updates without a lock of their own

| # | Row | Protection |
|---|---|---|
| RU-1 | Name, relationship | Changed only with its Persons locked. Two holders of Sh can meet: the second waits for the first, then finds another version and is refused |
| RU-2 | Historical Date | Changed before its owner, always first date before second. A date belongs to one owner (unique keys), so the only waiter is another writer of the same owner, in the same order. It is refused at the owner's version, and its change of the date is rolled back |
| RU-3 | Vocabulary rows | One row, then the history entry: terminal |

### 1.4 Unique keys

| # | Key | Who can contend | Finding |
|---|---|---|---|
| UK-12 | `person_identity_one_open_per_pair` (only PROPOSED and RESOLVED) | Two decisions about one pair; both hold the Persons Sh | The second waits. The first needs nothing more than its history entry. The second is then told that a decision is open |
| UK-13 | `friendly_number`, the primary keys, `(person_name_id, person_id)` | None | From a sequence, or new UUIDs |
| UK-14 | One owner per date column (4) | None | The date is the owner's own |
| UK-15 | Codes of the two vocabularies | Administrators | First write; terminal |

### 1.5 Triggers

V0026 adds no trigger that writes or locks another row. `person_relationship_rules` reads the type's category, which no writer
changes. `person_identity_reproposal_has_rationale` reads earlier decisions after the insert, hence after any wait at UK-12. The
others only reject a change. There is no deferred trigger; those of the restriction invariants belong to V0028.

### 1.6 Combination with the accepted order

People writers enter at Record (or later) and never take a File, content, operation, session, Source or Repository lock. No accepted
writer takes a Person. So the only shared levels are Record and the history entry, and a People writer that holds a Person
waits for no lock of an earlier level.

Limits: as section 5 of the audit. It is an analysis; the tests sample schedules and do not prove the absence of every cycle.

## Part 2. Privileges that People need with a separate runtime role

**PROPOSAL. NOT ADOPTED.** It matters only if durable ownership is activated. Today the ordinary product connects as the owner
of its schema and needs none of this. The candidate keeps the adopted allocation, so **People cannot be used in the candidate** until
the owner decides. Its other functions are unaffected, also the change history of the home page.

```sql
GRANT SELECT, INSERT, UPDATE ON person, person_name, person_relationship, person_identity_proposal TO <runtime>;
GRANT UPDATE ON historical_date TO <runtime>;                            -- adopted: SELECT, INSERT
GRANT INSERT, UPDATE ON person_name_type, relationship_type TO <runtime>; -- adopted: SELECT
```

| Privilege | Needed for |
|---|---|
| UPDATE on `person`, `person_identity_proposal` | Also for `FOR SHARE` and `FOR UPDATE` |
| UPDATE on `historical_date` | Correcting an expression; confirming or clearing a reading (HD-7). Planned for the first consumer of dates |
| INSERT, UPDATE on the two vocabularies | The Administrator's page (plan §7, item 8) |
| No DELETE, no TRUNCATE | Nothing of People is ever removed; triggers refuse it too |
| `friendly_id_seq_person` | USAGE comes with the adopted `ALL SEQUENCES`, provided that it is granted after V0026 |

Evidence: `PeoplePrivilegesIT` gives a role of its own database the adopted allocation plus this proposal and performs every People
operation; it then withdraws each privilege in turn, and each time something is denied. `AdoptedGrantsTest` compares the
product's statements with the adopted allocation: what is missing is exactly the People statements listed there.
`AdoptedGrants` is unchanged.

Later decision for the owner, with activation: adopt, narrow or refuse this allocation. Places and Mentions (WP3, WP4) will need
their own.
