# Genealogy Archive System
## D4-46 Assignment 2 — Focused independent re-verification
### DOC-01 through DOC-03 closure review · 2026-12-14

**Independent verdict — ACCEPT.** Close D4-46-DOC-01, DOC-02 and DOC-03. No remaining documentation finding prevents governing acceptance. Recommend owner acceptance of both the corrected governing commit and the associated new feasibility administrative commit. The documentation prerequisites for Assignment 3 are satisfied, subject to owner acceptance and separate explicit release. Assignment 3 remains on HOLD.

| Package | Disposition |
|---|---|
| FR-01 repository scope and preservation | ACCEPT |
| FR-02 DOC-01 token comparison | ACCEPT · CLOSED |
| FR-03 DOC-02 and DOC-03 | ACCEPT · BOTH CLOSED |
| FR-04 administrative and governing preservation | ACCEPT |
| FR-05 exact document identities | ACCEPT |
| FR-06 publication and observable workflow history | ACCEPT |

## FR-01 · Published objects and scope

| Published branch | Verified commit | Direct and sole parent |
|---|---|---|
| phase-4 | `b2cbd5836e9a761e9a971c76abb035cea06a5740` | `4aae551b05fb1edaa5f9cbb87c39328835c43353` |
| phase-4-gate-b-feasibility | `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` | `d135192779c055346f86524c59bc54898d6741cc` |

Read-only remote advertisement, Git object inspection and the full incremental diffs agree. Public main remains at `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`. The clean feasibility checkout tracks the new feasibility head. Local main `0b8f32b61947f38c1190c2d1acb6d4e9e8540d35` and local phase-4 `776af970c506a22314938f1a5397341709d1574f` were untouched. The D4-45 executable baseline resolves at `f87ff5fb1a0120754fdb4fb3139d911aa8dec5ed`.

The governing diff comprises the Phase 4 decision register, Architecture C boundary contract and Gate B plan. The feasibility diff adds a path-specific exact-byte attribute and the independent report, and updates only the decision register, readiness inventory and issues register. No executable, test, migration, script, workflow or operational tool changes appear in either diff. No implementation was transferred. The approved Revision 5 payloads and supplement remain intact. The 38-unit comparison and the prior engineering and archive audits were carried forward from the accepted review.

## FR-02 · DOC-01 complete-token closure

Contract §5.4:363, immediately after the existing complete-token definition and before the legacy restriction, contains exactly the approved paragraph:

> In T-1, T-4 and T-6, `<token fields>` denotes all six fields listed above. T-1 compares the complete token with the all-null state. T-4 compares the complete current token with the owner's exact expected token. T-6 acquires the row lock for and compares the complete old token used for the §5.3 decision, and updates only on that same exact match. A mismatch or incomplete observation refuses or rolls back as already specified. Existing operation, installation, host, transaction and lock predicates remain in effect.

The immediately adjacent complete-token and legacy paragraphs are unchanged. The four comparisons are at contract lines 394, 473, 500 and 507. Each left-hand row constructor uses this exact order: `effect_owner_instance`, `effect_owner_host`, `effect_owner_pid`, `effect_owner_started_at`, `effect_owner_process_id`, `effect_interval_id`.

| Comparison point | Verified right-hand row and governing effect |
|---|---|
| T-1 acquisition | Six NULLs positionally matched. Any non-null field makes the predicate false, including a partly populated token whose interval is null. Operation ID, installation identity, host identity, READY gate, advisory lock and outermost acquisition before effects remain. |
| T-4 release | `(:instance, :host, :pid, :started_at, :process_id, :interval)` is explicitly the owner’s exact expected token. Every position corresponds to its named left-hand field. Matching interval alone cannot clear the token. The complete-token clear, §5.1(a)–(c), outermost release and T-2 recovery remain. |
| T-6 row lock | `(:old_instance, :old_host, :old_pid, :old_started_at, :old_process_id, :old_interval)` matches the complete observed token used for §5.3. Operation ID and `FOR NO KEY UPDATE NOWAIT` remain, with zero rows requiring rollback and re-read. The short outermost transaction, operation advisory lock, lock timeout, E-1, E-2 and T-3 O-prefix remain. |
| T-6 update | Uses the identical old tuple and operation ID, in the same transaction after locking. The added example comment and closure paragraph bind the parameter values to the old token read for §5.3 and used unchanged for both comparisons. A refreshed token without a new identity decision cannot substitute. The complete update, reclaim event and COMMIT remain. |

PostgreSQL row-constructor `IS NOT DISTINCT FROM` compares corresponding values, with two nulls equal and a null distinct from a non-null. Each comparison returns a definite Boolean. Binding these parameters to the named token fields is the governing example’s stated contract. This verifies the notation and semantics from the documentation. No SQL or implementation test was run. [PostgreSQL 16 row and array comparisons](https://www.postgresql.org/docs/16/functions-comparisons.html)

The comparison is a database match condition. Eligibility independently requires the applicable §5.3 and §5.4 observations and authority. Thus null-safe matching cannot authorize reclamation of legacy, malformed, unsupported, incomplete or ambiguous tokens. Calendar attribution remains a member of the exact token comparison, while the versioned process field remains the observation identity. No field definition or six-column inventory change occurred.

**T-3 verified unchanged.** Its separate interval-ownership predicate still orders and fences EDTs. The three full-token write placeholders remain intact.

**E-2 is consistent.** The retained phrase “`NOWAIT` row lock on the exact old interval” describes the interval-specific fencing condition together with T-3’s O-prefix. The complete-token rule above and T-6’s actual lock predicate expressly include that interval as one of six required matches. The retained phrase contains no authorization to bypass those predicates. It does not create a material ambiguity or require further clarification. A changed token cannot obtain the T-6 lock through an interval-only match.

**DOC-01 CLOSED.** Four of four corrected comparisons verified. The previous independently established automatic-takeover protection remains effective. SAME, indeterminate identity, inappropriate host context and other outstanding eligibility conditions continue to prevent takeover.

## FR-03 · Metadata and historical baseline

- **DOC-02 CLOSED.** The Draft 8 header and §15 net-change entry both add the approved D4-46N inventory alignment phrase. Historical revision entries and §9.1’s six-column inventory are unchanged. Historical Draft 7 remains the accepted Gate A baseline, while the amended Draft 8 documentation still awaits owner acceptance.
- **DOC-03 CLOSED.** Plan §2 now says exactly “Historical planning baseline | At the original planning verification, phase-4 and origin/phase-4 were at 90de3ab, with a clean working tree.” The historical identity is retained and clearly distinguished from current state. This is the entire Plan diff. The Plan remains Revision 7.
- **DOC-04 and DOC-05 — owner-accepted observations.** The observations are recorded without corrective edits. P1 remains traceable, and the historical Gate A acceptance and amended draft status remain distinguishable.

## FR-04 · Administrative decisions and preserved boundaries

| Decision | Verified disposition |
|---|---|
| D4-46O | Feasibility register records the owner’s acceptance of the original independent report, its REVISIONS REQUIRED verdict and `d1351927` within reviewed scope. Acceptance of `4aae551b` was withheld. Report preserved exactly. |
| D4-46P | Exact wording and four predicates published under documentation-only scope. T-3 and unrelated conditions preserved. |
| D4-46Q | DOC-02 and DOC-03 corrected. DOC-04 and DOC-05 accepted as observations, with no corrective text. |
| D4-46R | Two direct documentation-only publications carrying one-time markers. No standing skip rule. |
| D4-46S | Builder correction status, independent verification, owner governing acceptance and separate Assignment 3 release are distinct. |

The administrative records preserve D4-46A–N and the accepted historical feasibility identity. The readiness and issues additions accurately record the prior review and pending independent status at the time of publication. The separate documentation register does not change engineering findings. The engineering population remains **43 closed, 16 partially closed, zero open, 59 total**, including D4-43-IR-02, D4-43-IR-03 and D4-44-IR-02 and all thirteen broader partials. No readiness credit was added.

The confined diff leaves Architecture C, historical Gate A acceptance, Proof 2(f)/(q), applicable operating restrictions and previously reviewed formal eligibility intact. AU-5, AU-6, AU-7, AU-9, OD-R5, OD-R10, D-8, B-7, named persistent authority, the D4-45 engineering verdict and D4-45H design-review requirement are preserved. No corrective implementation, implementation transfer or operational authority is granted.

## FR-05 · Byte identities and preservation

The preserved original Assignment 2 review at the new feasibility head has blob `33d2cd44d0b85d65a876b3b9570f3cafb50dbc2a`, **28,695 bytes**, SHA-256 `21753e826320095feb591405b4ab87401ee8740bebc65e36dfe8db6c2e6e5ec7`. It is byte-equal to the accessible F: original and has the path-specific `-text` attribute. The earlier independent review and companion remain at blobs `0432d425815945d621613eaee3130db00e802a1d` and `51c3ff2493687b2e2b646552f270db59082b7116` with their exact-byte attributes unchanged. The external bounded builder report was read and independently measured as **17,337 bytes**, SHA-256 `35edb22a25c107755c07493c1a1f23e92e7a73df0085cd0f005202e32827eb6c`.

| Governing artifact | Git blob | Bytes | SHA-256 |
|---|---|---:|---|
| Architecture C Draft 8 | `e3982b9798b602009282358e2b734d62b0241513` | 147,320 | `6f211ce1da8ab841ea5235021d7997879b4ea2be94556861186266d95e4ecfa7` |
| Gate B Plan Rev 7 | `38a77b94221ea846108ca393dd4487892cae3507` | 71,773 | `b7321ea7d5a885215d921434c4aeff06cc9b62a088a6f397baebea418f2ee5c1` |
| Phase 4 governing register | `4fb9c865c0e3caff79d9e629edf06ff36c27c2bc` | 89,354 | `57293ec8733c99bd3b8167e1ae69bfa3e6582fa973cd0771e1c8311625216909` |
| Execution prerequisites, unchanged | `75da8b6c0ff9ec8b884a51cd3fb55e6f1874ff82` | 6,184 | `6cbef160dc25ae2a09d56ac249255b9ba9f9e3975f693203a38b8f0da250a875` |

| Feasibility administrative artifact | Git blob | Bytes | SHA-256 |
|---|---|---:|---|
| .gitattributes | `9197d9b54165990ada236840badce0e33fd66d5e` | 1,028 | `57b431a5bf9dc460aaa478ca8f8147ea8bcdef2580a189f201a2e1d4bc2808d4` |
| Phase 4 decisions | `3583c9d78195509231b226a13fd68daa520ddef0` | 124,920 | `985b0c47c7b2471355929afa5ee38a6bf3c05bd0c75e4ffeffa6010752f42add` |
| Readiness inventory | `6699b897e656d1656d8bd97e3b6284d7245e8251` | 39,870 | `06f3c1bcb4360d6946d2147a68a8ac7c48949e5ab3ec7d869e822e150f531285` |
| Issues register | `138064fe3443981727fab55dcf3f6feb3e0dc0ca` | 131,116 | `4cc5b5bbc5ee1a784bd1295a245ec678e20334be3935f687c0eaf23fd409cd01` |

All independently computed lengths and digests match the commissioned or builder §15 values. The unchanged supplement retains the previous byte-exact comparison result against the approved companion.

## FR-06 · Publication and workflow history

Both final commit titles carry `[skip ci]`. Remote heads and direct parentage independently confirm the advertised result, with ordinary fast-forward ancestry. Both workflow diffs are empty. Read-only GitHub Actions queries against each exact final head returned no runs for push, pull_request, pull_request_target, workflow_dispatch, workflow_run and schedule. No later attributable run was found in those results.

The builder reports an atomic push between 06:06:48Z and 06:06:54Z on December 14 and six checks per commit over 5 minutes 24 seconds. Those timestamps, transport atomicity, and historical protection, ruleset and required-check conditions are builder-reported. Git objects and read-only workflow history establish the observed refs and workflow outcome, not the complete historical settings. No unauthorized publication or workflow activity was found.

## Final register, acceptance and stop

| ID | Original classification | Independent result |
|---|---|---|
| D4-46-DOC-01 | BLOCKING | CLOSED |
| D4-46-DOC-02 | MINOR | CLOSED |
| D4-46-DOC-03 | MINOR | CLOSED |
| D4-46-DOC-04 | OBSERVATION | Owner accepted, no correction |
| D4-46-DOC-05 | OBSERVATION | Owner accepted, no correction |

**Open documentation findings: zero. New discrepancies: zero.** Recommend owner acceptance of `b2cbd5836e9a761e9a971c76abb035cea06a5740` as corrected governing documentation and `d36e32485e6d6a46ff6fad11598bda9b73cc21a7` as the associated feasibility administrative record. The previously accepted `d135192779c055346f86524c59bc54898d6741cc` remains accepted within its reviewed scope.

The documentation is sufficient for later Assignment 3 release, after owner governing acceptance and a separate explicit release. This review confers no engineering or operational acceptance. No repository changes or unauthorized operations occurred. No tests, SQL, CI runs, archive checks, subsystem design or operational activity were performed. Additional paid expenditure **$0**. The report is in Codex outputs because the preferred F: destination is outside the writable roots.

**Gate A ACCEPTED · Architecture C RETAINED WITH SPECIFIED CONDITIONS · D4-45 engineering REVISIONS REQUIRED · D4-45H concentrated subsystem design review REQUIRED · AU-9 NOT AUTHORIZED · Gate B UNACCEPTED · Gate C NOT AUTHORIZED · WP2 HOLD · persistent operations, corrective implementation, live trust, credentials, enrollment, recording, export, retention and cleanup NOT AUTHORIZED · implementation transfer DEFERRED · clone and real stalled-copy calibration DEFERRED · corrected governing documentation PUBLISHED, owner acceptance pending · Assignment 3 HOLD · additional paid expenditure NOT AUTHORIZED.**

Review complete. Await owner instructions.
