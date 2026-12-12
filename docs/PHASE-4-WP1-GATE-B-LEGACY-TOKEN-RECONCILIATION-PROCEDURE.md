# Phase 4 WP1 Gate B — proposed offline legacy-token reconciliation procedure

**Status: PROPOSED (D4-41E, 2026-12-09; updated for D4-42G, 2026-12-10). Preparation only.** D4-42G retains this
procedure as a proposal. It requires independent backend identity and target-I/O quiescence evidence even after an ended
boot, and there is no automatic or operative clearing. This document is not an operative recovery authorization.
It authorizes no reconciliation, no token erasure and no automatic reclamation, and no tool implements it. Every actual
reconciliation needs a separate owner decision naming one specific operation.

**Scope.** This procedure covers an effect-owner token written before the versioned OS-native identity (D-1): a NULL
`effect_owner_process_identity`, or a malformed, unsupported or other-platform identity. Automatic handling of such a
token stays unchanged (refusal). E-1 is never established for it, and the operation stays blocked until this procedure
completes under its own authority. It applies to exceptional, documented needs only.

## 1. Preconditions (all required; any failure stops before any change)

| # | Condition | How it is established |
|---|---|---|
| P-1 | A separate owner decision for this one reconciliation, naming the Archive Instance, the operation ID, the token row and the operators. | Decision record identifier is cited in every audit entry. |
| P-2 | Exactly one operation is identified: its operation ID, effect interval ID, recorded owner fields and current state. | Read-only query by the maintenance operator, recorded verbatim. |
| P-3 | A durable before-state exhibit is taken. | The full row (all columns, `xmin`, `ctid`), the installation-state row, related claim and quarantine rows, and the target file's existence, size and SHA-256. Each item is hashed and stored outside the database before any change. |
| P-4 | The designated host and installation identity are verified. | The machine identifier digest (V-H), the installation ID and `installation_state` host binding must equal the token's host and the instance's recorded host. On a mismatch the procedure refuses: the token belongs to another host and only administrative resolution on that host applies. |
| P-5 | Every producer is persistently excluded. | M-2 freeze on every service (systemd mask or Windows start disabled with recovery actions removed). `verify-frozen` succeeds. The exclusion survives a reboot (D-8). |
| P-6 | The exclusive installation fence is held by the reconciliation session. | The fence is acquired through the accepted maintenance path, and an independent observer confirms it held for the whole procedure. |
| P-7 | The old owner has ended: **both** parts are always required (D4-42G). | **(a) Process.** One of: the OS-native observation of the recorded process (or its authoritative absence); or a verified ended boot. An ended boot means the current boot identity differs from the boot at the time of writing, which the exhibit must establish, with an unchanged designated host. A legacy token has no recorded boot, so the ended-boot form applies only when the instance's own records independently prove that the token was written before the current boot. **(b) Backend.** Independent PostgreSQL proof, from the server, that no backend of the recorded session remains (exact backend observation, GB-IR-04: backend PID and start time, or server start after the recorded write). An ended application boot **never** substitutes for (b): the database server may run on another host or may not have restarted. |
| P-8 | Target-I/O quiescence is established, **also after an ended boot** (D4-42G). | No open handle or pending I/O on the target path (Windows: pinned Handle; Linux: `/proc/*/fd` scan as root). The file's size and digest are stable over two observations at least the bounded interval apart. E-2 holds. An ended boot does not establish quiescence: another live process, a restarted service or a remote writer may hold the path. |
| P-9 | No contested or unknown-COMMIT state exists. | No unresolved recovery or reclaim interval touches the operation. An unknown-COMMIT classification from any earlier attempt refuses. |

## 2. Transaction (one operation; ordered locks; exact compare-and-set)

1. In one transaction on the reconciliation session, take the accepted lock order: installation state, then the
   file-operation row (`FOR NO KEY UPDATE`), then claim and quarantine rows in their accepted order.
2. Re-read and compare with the exhibit: the effect interval ID, the owner instance, host, PID and start columns, the
   identity column (NULL or the exact recorded text), the installation-state version and the operation state. Any
   difference refuses and rolls back.
3. Apply only an existing accepted recovery transition (the reclaim and recovery path of the contract), using the
   exact old interval and token values as the compare-and-set predicate (`WHERE effect_interval_id = :old AND
   effect_owner_* = :old_* AND effect_owner_process_identity IS NOT DISTINCT FROM :old_identity`). The procedure
   never writes a bare "clear the token" update. The new interval and owner are the reconciliation session's own,
   with its versioned identity.
4. Commit. Then read back from a fresh session: the row's new interval and owner, `xmin`, the transition's state, and
   the file's bytes and digest after any accepted file action.

## 3. Refusals

Refuse, and change nothing, on any of the following:

- a live, ambiguous, unsupported or unreadable observation;
- a wrong host or wrong installation;
- a mismatch between the exhibit and the current row;
- a contested interval;
- an unknown-COMMIT outcome;
- a missing exclusion or fence;
- I/O that is not quiescent;
- the absence of the decision record;
- an ended boot offered in place of the backend observation (P-7 (b)) or of target-I/O quiescence (P-8).

After a refusal, the instance stays frozen, and the outcome is recorded.

## 4. Audit record (durable, attributable)

For each run, record:

- the operator identity and the second operator or owner;
- the decision reference and the reason;
- the before and after rows with their hashes;
- the backend, process and boot observations;
- the I/O observations;
- the SQL statements, with row counts;
- the commit and fresh readback;
- the before and after byte evidence of the target file;
- timestamps (wall clock and monotonic);
- the final classification.

## 5. Reopening

A second operator, or the owner, reviews the audit record and signs it off before X-3 (d) restoration releases the
producers. No producer runs between the transaction and the signoff.

## 6. What is deliberately not provided

The procedure provides none of the following:

- a blind token-clearing mechanism;
- an operational token-erasure command;
- automatic reclamation of legacy, ambiguous or malformed tokens;
- support for mixed writer versions.

V9002.1 and the startup capability checks keep old writers out at the offline boundary: a writer without the
versioned identity refuses to acquire. Reviewed for D4-41 CP-01. D4-42G update: P-7 now requires the backend proof in
every case, and P-8 applies after an ended boot. Nothing operative is added: no tool implements the procedure, and no
reconciliation, erasure or clearing is authorized.

## 7. D4-44 §52 preservation note (2026-12-12)

This procedure is preserved unchanged as a **nonoperative proposal**. No legacy reconciliation is authorized, and
nothing in D4-44 implements or executes it. The following remain required:
- named single-operation owner authority;
- offline scope, with exact installation, host and token identity;
- independent process observation, independent database-backend observation and independent target-I/O quiescence
  (P-7, P-8);
- durable prestate, persistent producer exclusion (P-5), the exclusive installation fence (P-6) and ordered locks;
- exact compare-and-set, accepted recovery transitions only, and a fresh independent committed readback;
- byte and audit evidence (§4), with owner or second-operator signoff (§5);
- unknown-COMMIT refusal, and exclusion of mixed writers and V9002.1.

An ended OS boot does not by itself establish that a remote database backend has ended (§3).

Interruption handling is conservative. An interruption at any step leaves the instance frozen and is recorded. An
interruption whose transaction outcome is unknown is an unknown-COMMIT refusal. Its state is classified only from a
fresh committed readback after the attempting backend is independently confirmed absent. Nothing is retried without a
new owner decision.
