# Phase 4 WP1: implicit-lock audit

| | |
|---|---|
| Commission | D4-46 Assignment 108 §6; obligation D4-50G ("implicit-lock inventory"); contract B-1 and §5.4.2 |
| Examined | The product source of the WP1 closing increment, and the live catalog of V0001–V0025 on PostgreSQL 18 |
| Earlier analyses reused | `PHASE-4-WP1-LOCK-PROTOCOL-PROPOSAL.md` §2.2, §2.4, §2.5, §5 (made at `d2c96f2`, rechecked here against the current source); the analyses of increments C3, C6, C7, C9, C10, C11 and C12 in `PHASE-4-COMPLETION.md` |
| Kind of evidence | Analysis of source and catalog, plus one probe of PostgreSQL's row-lock behaviour on 16 and 18 (section 2). `LockSequence` sees announced locks only, so it confirms nothing here |
| Result | **No cycle and no violation of the accepted order was found among implicit locks.** No locking was redesigned. **Satisfied within the audited development scope** (D4-52, 2026-12-31, on the Assignment 109 independent review) |

## 1. Notation

- **Order** (contract §4.1): O → L0 → session S → File F → content Ct → worksheet row K → Record R → Source → Repository → L2 and later.
- O is an operation row; G a generation; Q a quarantine entry; U an unresolved-object record; PLO a `physical_location_owner` row.
- **KS, Sh, NKU, FU:** `FOR KEY SHARE`, `FOR SHARE`, `FOR NO KEY UPDATE` (every ordinary `UPDATE`), `FOR UPDATE`.
- **Ordinary:** the product as it runs today (advisory locks). **Owned:** durable ownership, which is not activated.
- **Terminal:** the holder waits for nothing after taking the lock, so it can end no cycle.

## 2. What can wait at all

A foreign-key check takes KS on the parent row. KS conflicts only with FU, with a deletion and with a change of a key
column. NKU does not conflict with it.

| Fact | Basis |
|---|---|
| No parent key changes | All 78 foreign keys reference a primary key and have no cascading action; identity triggers reject a key change |
| No parent row is deleted | The product deletes only from `file_capture_context`, `record_file`, `record_role`, `physical_location_owner` and `worker_presence`. No foreign key references these tables |
| FU is taken on six parent tables only | `archival_file`, `file_content`, `archival_record`, `capture_session`, `source`, `repository`. The other two FU targets, `file_capture_context` and `unresolved_object`, are no parents. Operation rows are locked NKU |
| A holder of KS can update the row although an FU request is queued, and a new KS is granted beside that queue | Probe on 16.11 and 18.1: with an FU request waiting, the KS holder's own update and another session's KS both succeeded at once; the FU request proceeded after the holder's commit. KS beside NKU was granted; KS beside a held FU waited |

So **29 of the 78 foreign keys can ever wait** (section 3, FK-1 to FK-6). The other 49 cannot (FK-7).

## 3. Consolidated table

### 3.1 Foreign keys

| # | Source of the implicit lock | Writer paths | Held when it is taken | Can it wait, and for whom | Consistent with the order |
|---|---|---|---|---|---|
| FK-1 | KS on **Ct** from `archival_file`, `file_content_generation`, `physical_location_owner` | Publication: `commitNewContent`, `commitShared`, `commitRepair`; the claim trigger of a generation | Ct FU (shared, repair), or Ct is the transaction's own new row | No | Yes |
| FK-2 | KS on **Ct** from `integrity_finding` | `IntegrityService` (missing, damaged, unprotected), `FileService.download`, the blocked reuse in `OperationProcessor` | Owned: Ct FU. Ordinary: nothing that another transaction can wait for; the finding is the first write | Yes, for a Ct FU holder: planner, publication, destruction intent, owned settlement. None of them waits for a finding that is not committed | Yes. The later Ct NKU of the same transaction needs no FU, so it is no deadlocking upgrade (section 2) |
| FK-3 | KS on **Ct** from `unresolved_object` | `commitRepair`, `quarantineSuperseded`, `claimBecomesUnresolved` (blocked copy, cancellation, stopped repair), `newRecord` of a destruction | Owned: Ct FU. Ordinary: `commitRepair` holds it; the others may hold their own O NKU | Yes, for a Ct FU holder. That holder next waits only for its **own** O (planner, publication), or for repairs whose advisory locks it holds (destruction). The waiting transaction's O is neither | Yes. In ordinary operation O → Ct occurs for the own O only; see 4.1 |
| FK-4 | KS on **F** from `file_operation.parent_file_id`, `file_operation.file_id` (deferred to COMMIT), `file_derivation` (2), `archival_file.replacement_file_id`, `file_capture_context.file_id`, `record_file.file_id` | Reception; destruction intent; publication of a derivative; adding to a session; linking and grouping | `file_id`: F FU or own new File. Derivation: parent FU, child own. Replacement: KS taken before in UUID order. Session and links: Sh taken before, in order. Reception: only its own new O and its batch/item key | Only reception, for an F FU holder. No F holder can wait for an operation that does not exist for it yet, nor for a batch/item key | Yes (C6) |
| FK-5 | KS on **S** from `archival_record`, `capture_session_group`, `grouping_run`, `file_capture_context`; KS on **R** from `record_file`, `record_role`, `citation`, `capture_session_group`, `grouping_run_group`, `file_capture_context.applied_record_id` | Session, grouping, Record, link, role and citation services | S FU, and R FU or an own new Record | No | Yes (C7) |
| FK-6 | KS on **Source** from `archival_record`, `citation`, `capture_session`, `file_capture_context` override; on **Repository** from `source`, `capture_session`, `file_capture_context` override | The same services; `CatalogService` | S, K or R, in the order; a Source update holds Source and then takes KS on Repository | Yes, for a catalog update. A Repository update is terminal. A Source update then waits at most for a Repository update | Yes. These are the last levels and are entered from above only. A session or override takes KS on both in one statement; no holder of Repository FU waits for a Source |
| FK-7 | KS on `app_user` (21), `file_operation` (9), `storage_volume` (8), `record_classification` (2), `integrity_scan` (2), `integrity_finding` (2), `grouping_run` (2), `file_upload_batch` (2), `record_role_type` (1) | Every writer | Any | No: these rows are never locked FU, deleted or given a new key. For `app_user` this depends on C3 (D-LP-9(a)): role changes are ordered by an advisory key and not by FU. For `file_operation` it depends on `note` taking NKU | Yes |

### 3.2 Unique keys and uniqueness

An insert waits for another uncommitted insert or deletion of the same key.

| # | Key | Who can contend | Protection | Consistent |
|---|---|---|---|---|
| UK-1 | `file_content_generation`: `(content_id, generation)`, `(volume_id, storage_path)`, one CURRENT per content | Publications of repairs of one content | All hold Ct FU; new content is private. **Since this increment** ordinary planners also choose the number under Ct FU and above every planned one, so two operations no longer plan one location | Yes |
| UK-2 | `physical_location_owner`: `(volume_id, path)`, one row per operation | `markTargetCreated`; the claim trigger of a generation | The path is the operation's own. The claim follows an exclusive file creation and is the last lock but the event insert. A generation claims under Ct FU or for private content | Yes |
| UK-3 | `unresolved_object` `(volume_id, path)` where OPEN | `recordIfAbsent` in FK-3's paths | A path belongs to one content or to one operation. Owned: Ct FU. Ordinary: the operation's advisory lock; a destruction holds those of every other writer. `commitRepair` records the superseded path, which is no operation's target | Yes |
| UK-4 | `quarantine_object` `(volume_id, quarantine_path)` | `intend` | The path contains the operation id; one statement | Yes |
| UK-5 | `file_operation` `(batch_id, item_key)` | The same item received twice | First write of the transaction. The holder may still wait for F (FK-4), whose holder never waits for this key | Yes |
| UK-6 | `file_operation_event` `(operation_id, seq)` | Event writers of one operation | Each has locked or updated O before, in the same transaction | Yes |
| UK-7 | `file_capture_context`: `(file_id)`, and `(capture_session_id, sequence_number)`, which is deferrable | Adding, removing, compaction | Insertion in ascending File order after S and F. Removal takes nothing afterwards but history. Sequence numbers only change under S | Yes (C7) |
| UK-8 | `record_file`, `capture_session_group`, `grouping_run_group` primary keys | Linking, grouping | R or S held | Yes |
| UK-9 | `integrity_finding_observation` `(scan_id, finding_id)` | Observations of one scan | Only its own content's findings; the holder needs nothing that the waiter has | Yes |
| UK-10 | `storage_volume` active name, `app_user` lower(username), `archive_instance`, `friendly_id_series`, vocabulary codes, `worker_presence` | Administration, start-up | First write; outside the archival order | Yes |
| UK-11 | Primary keys that are new UUIDs; `created_by_operation`; `ingest_operation_id`; friendly numbers | None | Private, or from a sequence. `nextval` holds no lock until commit | Yes |

"One open finding per kind and location" has no database key. It causes no wait; duplicates are possible, as before.

### 3.3 Triggers

The catalog has 7 functions that write or lock other rows. All other triggers only reject a change or read.

| # | Trigger function | Rows it reaches | Held when it fires | Consistent |
|---|---|---|---|---|
| TR-1 | `archival_file_restriction_cascade` | Descendant Files, NKU, in the order the plan reaches them | `FileService` has locked the File and all descendants before, in UUID order, and tries again if the set grew | Yes (C6) |
| TR-2 | `file_derivation_inherit_restriction` | Parent File Sh; the new child NKU | Parent FU; the child is the transaction's own | Yes |
| TR-3 | `file_content_vacates_current_generation` | The content's CURRENT G, NKU | Ct NKU or FU | Yes, Ct → G. In ordinary operation settlement and release take G without Ct, but wait afterwards at most for an O that they own |
| TR-4 | `file_content_missing_retires_ownership` | O rows that claim the current generation's location, NKU | Ct | Reaches no committed row: a location has one owner, and a generation's is not an operation's (V0016, V0017). Owned: refused before, if there is such a claim | 
| TR-5 | `file_content_generation_retires_ownership` | O rows that claim the generation's location, NKU | G, and Ct as in TR-3 | As TR-4 |
| TR-6 | `file_operation_claims_location` | PLO: deletes the own row, inserts the new one | O | Yes; UK-2 |
| TR-7 | `claim_physical_location` (called by TR-6 and by a generation's insert) | PLO, by insertion | O, or Ct and G | Yes; UK-2 |
| TR-8 | Deferred checks: single owner (2), unresolved generation has a record (2) | Read at COMMIT, no lock | All locks of the transaction | Yes: nothing waits. Two transactions that do not see each other are excluded by UK-2, not by these reads |

### 3.4 Other sources

| # | Source | Finding |
|---|---|---|
| OT-1 | Several rows in one `UPDATE` | Link exchange and sequence compaction: under R or S. Grouping closes stale runs under S. `releaseTargetsAt` reaches at most one row, because PLO admits one claimant. The receiver's renewals are separate transactions since C5. None can meet another in the opposite order |
| OT-2 | Table locks | Ordinary statements take only mutually compatible modes. `archive_instance` is locked `SHARE ROW EXCLUSIVE` as the first statement of the initialisation |
| OT-3 | `FOR UPDATE SKIP LOCKED` (jobs) | Never waits. A job is inserted in the transaction that requests it; the table has no foreign key and no key but its new UUID |
| OT-4 | Cascading actions, rules, exclusion constraints, partitions | None in the catalog |
| OT-5 | Advisory locks | Explicit; C3, C4 and contract §4. The ordinary destruction intent takes them by trying, for two seconds, before any row |
| OT-6 | Development control schema (test resource V0026; V0027 since WP2, V0028 since WP3) | No foreign key. Its unique keys and the `installation_state` row are locked at L0, before every row above (C1, C12). Not in the product |

## 4. Relationships that rest on more than the order

### 4.1 Ordinary planning after the GAS-P4-004 correction

Planning now takes **Ct FU, then its own O NKU**. That is the sequence already accepted for a shared publication (Ct → O) and for the
creation of a copy (Ct Sh → O). `commitRepair` takes its own O and then Ct. The two cannot meet on one O:

| Other transaction | Why there is no cycle with a planner of operation A |
|---|---|
| Publication, creation, block or cancellation of **A** | Needs A's advisory lock, which the planner holds |
| `commitRepair` of B on the same content | Holds O(B), waits for Ct. The planner waits for O(A) only |
| Retry, note, renewal, staging mark on A without the advisory lock | One row, then the event: terminal |
| Settlement of a move (ordinary: Q → claiming O → U → G) | Takes no Ct and only an O that claims the location. A planned operation has no claim |
| Destruction intent (F → Ct → repairs' O) | Holds every repair's advisory lock first, or refuses |
| Destruction's completion (… → Ct → released O) | Holds the advisory locks of every writer of the content |

### 4.2 Ordinary paths that do not take Ct first

Settlement, release and closing of unresolved objects, integrity decisions and a destruction's completion take Ct first only with
durable ownership. In ordinary operation they are as they were before WP1. This is known (proposal P2-8a to P2-8f). The accepted replacement
(D4-31; increments C9 to C11) reaches the ordinary product only with activation. The table above finds no deadlock among their implicit locks; it does **not** state that
they have the protection of the accepted protocol.

## 5. Limits

- Analysis, not exhaustive execution. The guard does not see these locks, and no test proves the absence of every cycle.
- It covers V0001–V0025 and today's writers. A new foreign key, unique key, trigger or `FOR UPDATE` on another table needs
  its own row here. That applies to WP2 in particular: [`PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md`](PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md).
