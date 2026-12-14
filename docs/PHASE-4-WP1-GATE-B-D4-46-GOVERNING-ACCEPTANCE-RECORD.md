# Phase 4 WP1 Gate B: D4-46 governing acceptance record

**Owner acceptance record (D4-46T, D4-46U, D4-46V; owner-approved 2026-12-14).** Recorded on the feasibility branch.

This record identifies commits that were already published and accepted. It does not extend acceptance to the commit
that adds it, or to any later commit. The exact governing commit below, together with this record, establishes the
accepted governing baseline. The governing branch keeps its historical "pending acceptance" headings unchanged.

## Accepted commits

| Role | Branch | Commit | Parent |
|---|---|---|---|
| Corrected governing documentation | `phase-4` | `b2cbd5836e9a761e9a971c76abb035cea06a5740` | `4aae551b05fb1edaa5f9cbb87c39328835c43353` |
| Associated feasibility administrative record | `phase-4-gate-b-feasibility` | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` | `d135192779c055346f86524c59bc54898d6741cc` |

The earlier feasibility administrative record `d135192779c055346f86524c59bc54898d6741cc` remains accepted within its
reviewed scope (D4-46O).

## Accepted governing documents (at `b2cbd58`)

| Document | Git blob | Bytes | SHA-256 |
|---|---|---:|---|
| [`PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md`](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md), corrected Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| [`PHASE-4-WP1-GATE-B-PLAN.md`](PHASE-4-WP1-GATE-B-PLAN.md), corrected Revision 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| [`PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md`](PHASE-4-WP1-GATE-B-EXECUTION-PREREQUISITES.md) | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |
| `PHASE-4-DECISIONS.md` (governing register) | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |

The historical Draft 7 contract (`5cfb0b4df6cf244950d6dca52715ffd5c30504b5`) remains the Gate A acceptance baseline
under D4-33. Corrected Draft 8 is the accepted governing amendment, and Gate A acceptance remains in effect.

## Owner decisions

| Decision | Content |
|---|---|
| **D4-46T** | Accept the final focused independent verdict of **ACCEPT**. Accept independent closure of DOC-01, DOC-02 and DOC-03. Preserve the final focused independent report. Conclude Assignment 2. |
| **D4-46U** | Formally accept governing commit `b2cbd58…` and feasibility administrative commit `d36e324…`. Establish the corrected Draft 8 contract, the Revision 7 plan and the exact execution-prerequisites supplement as the governing baseline for Assignment 3. No Gate B, engineering or operational acceptance. |
| **D4-46V** | Explicitly authorize Assignment 3, the concentrated preparation-control subsystem design review required by D4-45H and D4-46C, together with its documentation-only records and proposed design deliverables. No corrective implementation. |

## Independent verification

| Review | Path (feasibility branch) | Git blob | Bytes | SHA-256 | Verdict |
|---|---|---|---:|---|---|
| Assignment 2 independent governing incorporation review | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-INDEPENDENT-GOVERNING-INCORPORATION-REVIEW.md) | `33d2cd44d0b85d65a876b3b9570f3cafb50dbc2a` | 28,695 | `21753e826320095feb591405b4ab87401ee8740bebc65e36dfe8db6c2e6e5ec7` | REVISIONS REQUIRED (of `4aae551`; historical) |
| Assignment 2 focused independent re-verification | [`PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md`](PHASE-4-WP1-GATE-B-D4-46-ASSIGNMENT-2-FOCUSED-INDEPENDENT-REVERIFICATION-REPORT.md) | `10a7686d2b1cbfbfc80eddd747160008ba14c28c` | 14,476 | `2612232417c589bb43f6c140616743279885f8f725c049122ada39abd7f19116` | **ACCEPT** (of `b2cbd58` and `d36e324`) |

## Documentation findings (final)

| ID | Original classification | Disposition |
|---|---|---|
| D4-46-DOC-01 | BLOCKING | Independently **CLOSED** |
| D4-46-DOC-02 | MINOR | Independently **CLOSED** |
| D4-46-DOC-03 | MINOR | Independently **CLOSED** |
| D4-46-DOC-04 | OBSERVATION | Owner-accepted; no correction required |
| D4-46-DOC-05 | OBSERVATION | Owner-accepted; no correction required |

There are zero open documentation findings. The first review's verdict of REVISIONS REQUIRED, for `4aae551`, remains
the historical record. The correction history is in [`issues.md`](issues.md).

## Status

- **Assignment 2:** complete and accepted.
- **Assignment 3:** released (D4-46V). It covers design only.

## Continuing restrictions (unchanged)

- Gate A ACCEPTED. Architecture C RETAINED WITH SPECIFIED CONDITIONS.
- D4-45 engineering REVISIONS REQUIRED. The engineering register stands at 43 CLOSED, 16 PARTIALLY CLOSED, 0 OPEN (59).
- D4-45H concentrated subsystem design review is REQUIRED; Assignment 3 is now authorized to perform it.
- AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD.
- Persistent operations NOT AUTHORIZED. Implementation transfer DEFERRED. Corrective implementation NOT AUTHORIZED.
- Actual trust verification, credentials, enrolment, recording, export, retention and cleanup NOT AUTHORIZED.
- Clone and real stalled-copy calibration DEFERRED. Additional paid expenditure NOT AUTHORIZED.
