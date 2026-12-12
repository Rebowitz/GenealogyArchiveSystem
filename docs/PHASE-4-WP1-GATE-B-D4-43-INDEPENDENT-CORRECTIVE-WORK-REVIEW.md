# Genealogy Archive System
## Phase 4 · Work Package 1 · Gate B
### D4-43 independent corrective work review · 2026-12-12

**Verdict: REVISIONS REQUIRED. Architecture C: RETAIN WITH SPECIFIED CONDITIONS. Engineering gate: CONTINUE with bounded corrections.**

The hosted W16 observer lifecycle and the recurring Windows Maven extraction issue are closed. The Windows data-directory default-owner correction is supported. Three preparation deficiencies require bounded corrections before their affected stages: privileged application-directory admission, authorized evidence completeness and retention, and strict resource admission. Hosted preparation, archive reconciliation and source acceptance carry their own evidentiary weight. Actual persistent and formal outcomes remain deferred.

## 1. Scope, authority and reviewed state

| Item | Identity |
|---|---|
| Feasibility starting point | `a9b068d71c00a6ef7719ee90e33aabf06890db04` |
| Authorization and prior review preservation | `2762acddc226c61582a87b2025c11cf269eaa7b9` |
| Applicable targeted W16 execution | `293b0e6839cea80777d25ada7102eb95c19b47e4` |
| Last executable change | `b3307f4d0a3b41e50852ad6c6971c15bcbbf3d6d` |
| Intermediate records | `4a835c5ec7ba31c450a26b94ca42c8d81357182d` |
| Reviewed published feasibility head | `99aae3369a540a7794a44ed19986c3358f7345fe` |
| Governing phase-4 | `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1` |
| Phase-2 | `76adf06d53ca4d1af8faa76b61bdbd535c971cac` |
| Main and Phase-3 accepted reference | `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4` |
| Accepted contract file baseline | `5cfb0b4df6cf244950d6dca52715ffd5c30504b5` |
| Accepted Rev 6 plan file baseline | `709da2cc181caf8d3245a29c8bed557a866ebf60` |

The local checkout was clean and local and published feasibility heads matched. The 16 commits from the starting point and the contract and plan file comparisons support the stated scope. The final two commits change records alone. No operative authorization record was present in tracked changes. D4-43A–H cover the bounded installer, extraction, regression and shakedown, synthetic persistent preparation, resource and clone investigation, proposed wording, and preservation and holds. No evidence reviewed indicates an expansion beyond those permissions.

The consolidated builder report is 74,012 bytes, SHA-256 `8e0147d1b5566cffb5905621f2f9ace7ff0fbafa9148697286cb60d6b496a233`. The published D4-42 independent review blob is byte-identical to the external original, 39,291 bytes with SHA-256 `30880f88baf9f0683c6a472c7e896e63db9ed43649947a65b85d1534f0f1e072`. The tracked path is marked `-text`. The external D4-41 independent review matches SHA-256 `68da2431e6c08f3334d10f2a76dd0648ca466c2ee1be073f279b525749da6feb`. The 16,436-byte D4-42 interim report matches SHA-256 `2cd7089e82e1b3862ea545dd71f536fc772efff218cb527af8a0879af5c1216c`. Accepted requirement boundaries, including worker-only archival mutation, attributable readback, exact exclusion and conservative refusal, remain in force.

## 2. Corrective package dispositions

| Package | Independent disposition |
|---|---|
| CP-01 | **PARTIALLY ACCEPTED.** Atomic data-tree ownership and service behavior accepted. Privileged AppDir admission remains open. |
| CP-02 | **ACCEPTED.** Pinned JDK extraction and final guarded Windows preparation verified. |
| CP-03 | **ACCEPTED.** Applicable W16 lifecycle verified. Filter fix accepted at source with historical evidence preserved. |
| CP-04 | **PARTIALLY ACCEPTED.** Same-byte medium and admission mechanisms accepted as preparation. Expected evidence and retention authority require correction. Live admission remains deferred. |
| CP-05 | **PARTIALLY ACCEPTED.** Checkpoint-free sequence and saved-state reserve supported. Strict resource admission requires correction. Windows clone infeasible within presently evidenced resources. |
| CP-06 | **PARTIALLY ACCEPTED.** Reconciliation and regression accepted. Recommend individual Revision 4 dispositions and wording changes below. |

### CP-01 · Windows installer and service identity

`a2a1e319ceca8471f52c08d0f3c97a4b420a1fd3` builds DirectorySecurity with Administrators owner and protected DACL and passes the descriptor to the creation API for the enumerated missing DataDir ancestors and designated children. `deploy/windows/service-config.ps1:69–100` checks existence, native owner and descriptor, and reparse status. `deploy/windows/install-services.ps1:81–112` performs the existing-chain check before changing ACLs and creates missing components in order. Missing ancestors admit read/traverse to the two exact service SIDs, and the protected installation directories initially admit SYSTEM and Administrators. A newly returned path receives independent native checks. These checks are path-based. Within the approved quiescence model, matching trusted parent and object descriptors remove ordinary-user mutation authority, and ambiguous existing or mismatched objects must be refused. The review does not extend the model to a concurrently acting trusted administrator.

`WindowsTrustedChain.java` and the `Cli.java` chain modes evaluate placement from the services' trust model, with the installer's current individual SID excluded as an ownership exception. At runtime each service is evaluated as its own exact principal. Unsupported owners, unsafe descriptors and reparses are refused before the data-tree updates by the examined preflight path. Supported reinstall preserves owner and deliberately reapplies installation ACLs to the admitted data tree. Existing shared ancestors are inspected without re-owning or regranting them. ACL admission establishes the object's security shape, while provisioning ownership and intended use of an independently prepared data tree remain operator facts.

The initial test wrongly assumed that an elevated runner's default owner was its individual SID. `dcf71fc365d2d50d6f3f8b6605f21c01ccada736` and `a11af6be054a5abd0da9e98474c0e016ebe0d635` explicitly establish the default using `scripts/ci/GasTokenOwner.cs` and derive the owner premise from the native descriptor, refusing ambiguity including LA/RID-500 trustee interpretation. The builder records W16/W18 jobs `149795210648` and `149795210293` in run `48729493215`: previous primitive refused, 11 fresh objects Administrators-owned with protected DACL, shared ancestors unchanged, unsafe owner/descriptor/reparse refused read-only, supported reinstall with owners unchanged. Final CI corroborates this installer path and full Windows service behavior. Green evidence includes both exact virtual identities, worker archive and byte-exact retrieval, web denial of archival mutation, recovery of a staged upload after worker restart, and graceful stop. The adverse run `48720024725` exposed loss of inherited wrapper-log rights. `a75b7a7f9213677609523c4b5e6526914b5bf2f3` restores exact service SID Modify specifically on `logs\service`, preserving the archival boundary. The privileged AppDir path remains separately actionable below.

### CP-02 · Guarded Windows Maven extraction

`9c6c53b04603b4a4f28f0ec9ff46e21b221b494b` changes the Windows bootstrap to the approved JDK source launcher and `gateb/ci/SafeUnzip.java`. The same Maven archive and SHA-512 pin govern download and extraction, with no new downloader cache or unpinned extractor. The bounded admitted bytes are parsed for central- and local-entry agreement and validated before promotion. Traversal, absolute forms, Windows ambiguous and reserved names, duplicate/case aliases, unsupported types including symlinks, malformed or inconsistent headers, size and expansion excess, missing required files, and inventory drift cause refusal. The private extraction tree is checked against its manifest and the promoted tree is verified before use. This distinction matters because JDK ZIP streaming reads local entry headers. [JDK ZipInputStream documentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/zip/ZipInputStream.html)

Builder controls report SafeUnzip 31/0 on both guarded platforms and bootstrap 9/0 Windows, 8/0 Linux. Final guarded jobs independently establish availability on the published head. The legacy/Linux Maven Central HTTP 429 failures are continuing infrastructure exposure with no product case credit. D4-42-IR-01 closes for the Windows extraction mechanism.

### CP-03 · SD-38 and cross-baseline applicability

The targeted plan at `8abf8961d696d46ad63d8a929b552437222e6be2` precedes request `sd-20261211-38` at `293b0e6839cea80777d25ada7102eb95c19b47e4`. Run `48729493224` selected P1/V-R/F-T and Proof 2(f), including protected placement. W16 is the outstanding final hosted discriminator. The other cells are shared-matrix corroboration.

| Attempt/cell | Job | Original artifact | Scope |
|---|---:|---:|---|
| 1 W16 | 149801758381 | 16496061378 | Target lifecycle and dependent evidence observed |
| 1 W18 | 149801758412 | 16494909100 | Corroboration |
| 2 W16 | 149811388776 | 16497056556 | Target result reproduced |
| 2 W18 | 149811388707 | 16497565902 | Corroboration |
| 2 L16 | 149811388747 | 16496775682 | Incidental portable coverage |
| 2 L18 | 149811388749 | 16496422776 | Incidental portable coverage |

Both W16 journals have zero refused reuse and empty problem lists. They show retirement based on SCM absence or OS exit before reuse, including the ordinary-exit and positive lifecycle routes. P1(5) cross-account observation is REFUSE and privileged observation SAME within the scheduled 180 s ±90 s observation window. Live P1(7) negatives refuse and wrapper SAME is attributable. Proof 2(f) shows live refusal, post-exit reclaim and conservative retained-handle refusal. The placement witness observes the actual service identities simultaneously live, with unsupported ownership, ordinary-user mutation/WRITE_DAC, reparse and replacement refusals represented in the selected evidence.

Each of the four Windows observations is 21 PASS, 2 baseline diagnostic FAIL, 18 NOT_RUN, one INVALID. Each completed Linux attempt-2 cell is 21 PASS, 1 diagnostic FAIL, 19 NOT_RUN, one INVALID. The diagnostic failures retain their Java baseline attribution. Linux attempt 1 yielded no case observation. Attempt 2 followed a single rerun of the failed legacy infrastructure job, with dependents rerun by GitHub. Attempt 1 legacy job `149798052123`, artifact `16493819025`, failed at Central HTTP 429. Attempt 2 legacy job `149810907128`, artifact `16495633227`, succeeded. No behavioral failure warranted infrastructure retry.

Both historical filtered cases preserve `(p) backend identity` INVALID in all six completed observations. `Proof2Runner.java:91–92` adds both guarded identifiers `(p)` and `(p) backend identity` at `b3307f4d0a3b41e50852ad6c6971c15bcbbf3d6d`. The source now maps deliberate exclusion to NOT_RUN and leaves execution unchanged when selected. GAS-P4-033 closes as a source/bookkeeping correction. An attributable hosted post-fix observation is absent. Record it during the next independently needed filtered run if one occurs. The change has no basis for a dedicated broad rerun or reinterpretation of the existing INVALID results.

The operative Windows observer and selected schedules are byte-identical across the executable interval following SD-38. GAS-P4-021 and 027 close for hosted retirement accordingly. The same narrow diff leaves the separately accepted F-O and F-R mechanisms, T-2, migration corpus, backend classification and rename preparation evidence applicable. Actual persistent/real-kernel obligations and formal result classification stay separate.

### CP-04 · Persistent authority and evidence

`5fdbc64e06d3b77adba4ba696f3766210c63a8bc` corrects the prior record reread in `gateb/vm/07-AuthorityMedium.ps1:24–95`. The guard-admitted bytes and bindings feed the medium, the ISO is checked back against admitted contents, incomplete material remains partial, and attachment records identify the VM by GUID. The host authority path admits the exact configured gh image, protected owner/DACL and image before start, narrows config and environment, pins the REST request, bounds helper lifetime and output, and requires attributable retirement. The owner-variable value must come through an independently controlled repository channel. An actual owner role/permission verification and retrieval with the admitted binary are still required.

The guest path rejects ambiguous/wrong optical descriptors and binds record, digest, generation, stage, guest identity and expiry. Entry-point admission verifies the actual JDK/build/configuration/script inputs and applicable request via `PersistentRequests.admit`. `7b2ba4731b24ce637f3470a9298b340e9a4c23f3` routes the V-H(5)/(6) recorder through that admission. `169e4e2abfbb1963c2ff3ece838b2ddf3f715bba` fixes platform-dependent synthetic path premises. Earlier Linux Prepare in `48724150131` had two failures of 602. Both final prepares have 603/0. This supports GAS-P4-029 and 030 source closure.

Export checks safe labels, exact VM/evidence volume and manifest/member integrity, and checks a historical attached descriptor. Cleanup checks GUID targets and retained copies before workspace changes. Those controls are accepted within their tested inputs. D4-43-IR-02 identifies the missing independent expected-evidence and preservation binding. Synthetic coverage includes FC-06 23/0 and CP-04 PowerShell 53/0 per builder. These tests demonstrate request and member checks within fixtures. They leave live owner authority, historical attachment/current generation correlation for every expected record, and completeness against a frozen schedule outstanding.

| Readiness class | Independent disposition, accountable party, next-stage effect |
|---|---|
| Corrected preparation mechanisms | Same-byte handoff, host process, guest admission and common recorder path accepted as source mechanisms. Builder repairs IR-02 before evidence-bearing recording/export; IR-03 before any storage-changing stage. |
| Builder-verified synthetic controls | Reports and final hosted self-checks support bounded positives and negatives. Builder supplies regressions for owner limits, incomplete discovery, missing expected runs and mixed-generation evidence. |
| Owner trust-boundary prerequisites | Owner independently verifies authoritative variable writers, protected repository, credential, exact parent/image and approved host. Requires owner decision and recorded evidence before operative authority. |
| Actual host/guest admission | Operator, under separate authority, verifies live limits, guest identity/boot, actual medium ledger attachment and exact executing inputs. Blocks escalation from admission to recording. |
| Unexecuted persistent behavior | Operator needs separate schedules for V-H(5)/(6), D-8, B-7 reboot/interruption and Linux exact restoration, recording/resume and eventual retention. Lack of execution remains a verification obligation. |
| Future named authorizations | Owner stages provisioning, enrollment/medium, recording/resume, export/cleanup, clone and real copy separately. Scope, limits, expected evidence and stops must be explicit. |

Read-only trust and planning preparation can proceed if the owner commissions it. Storage-changing initial admission requires IR-03 correction and independently verified owner-channel prerequisites. If IR-01 affects the installation used for that stage, close it first. IR-02 blocks evidence-bearing schedules and destructive cleanup. FP-IR-01 and GAS-P4-012 remain partial. No persistent VM, live authority, medium, export or cleanup was exercised for this review.

### CP-05 · Checkpoint-free Windows resource planning

The `343cc707923e57a582f30bf36987dda68f1811bb` procedure maintains one active guest, fixed workspace `F:\GAS-GateB`, Linux 4 GiB RAM/40 GiB dynamic disk, Windows 6 GiB/80 GiB, 140 GiB ceiling (150,323,855,360 bytes) and 30 GiB floor (32,212,254,720 bytes). It reserves dynamic growth to virtual maxima, saved state for registered guests, transition-specific growth and 5 GiB headroom. Windows recovery uses registered VM identity and VM-off steps with no Windows checkpoint. The latest active GUID lookup addresses the stale historical identity, while fixed active-guest and actual VM/volume admission still need live evidence. Builder CP-05 synthetic controls report 43/0. The guards need IR-03 correction before operative use.

| Phase | Projected fully grown GiB |
|---|---:|
| P0 | 14 |
| L1/L2 | 60, with additional 16 MiB qualification |
| L2c optional single Linux checkpoint | 102 |
| L3 | 64, or 106 with L2c |
| L4 | 18 |
| W1/W2 | 106, with additional 16 MiB qualification |
| W3 optional calibration | 114.5 |
| W4 combined peak | 118.5 |
| W5 after cleanup | 0 |

Owner arithmetic: 6 media + 80 base + 2 evidence + 18 already counted + 8 scratch + 0.5 ETW + 4 export = **118.5 GiB** (127,238,406,144 bytes), leaving 21.5 GiB (23,085,449,216 bytes) against the ceiling. Builder's phase model uses 6 GiB for saved state. Retaining both 6 GiB terms whenever concurrently present gives **124.5 GiB**, a 15.5 GiB ceiling margin and a 46 GiB modeled free remainder if the builder's reported 52 GiB otherwise holds. Without W3 the builder projects 110 GiB. Recompute actual media residency, saved state, transient growth and free space immediately before each authorized transition. This is planning arithmetic.

| Windows V-H(6) option | Peak GiB | Over ceiling |
|---|---:|---:|
| Full clone at W2 | 188 | 48 |
| Clone with export | 192 | 52 |
| Clone with calibration resources | 200.5 | 60.5 |
| Copy-based import transient | 268 | 128 |

The projected F: floor implies about 140.5 GiB maximum on the currently modeled volume, so raising the workspace ceiling alone fails. Frozen-parent differencing is only a candidate at measured, bounded child growth **P ≤19.5 GiB** including the stated phase reserves. Authorize planning or an expressly scoped measurement only if a frozen independently identified parent, estimated and enforced child and transient bound, protected lineage, merge/export margin and abort condition can be shown. A separately admitted volume is an owner option requiring capacity and policy decisions. A fresh rebuild can serve its own proof, while V-H(6) clone credit requires source-derived state and fresh guest OS identity evidence beyond a new Hyper-V GUID. The Linux 106 GiB copy is a planning case without the optional L2c checkpoint. No clone or storage acquisition is recommended now.

## 3. CP-06 · Proposed governing amendments Revision 4

The proposal is 35,077 bytes, SHA-256 `f2671ee95628801e051f52cdb25ecc456c60f2e5c1e9368ba5fe06ef61fc26c2`, drafted at `aca3b0f4e7974096e52226f87ea7a6c6181566f3`. The governing contract and Revision 6 plan remain the comparison baselines.

| Item | Recommendation |
|---|---|
| A | Accept the completed administrative reconciliation and retain provenance and existing holds. |
| B-1 | Recommend adoption of versioned PID and host binding as proposed. |
| B-2 | Recommend adoption of the supported Linux observation-context rule. Retain D-8 actual host and boot witness as outstanding. |
| B-3 | Recommend adoption of the substantive authoritative absence, executable prelaunch trust and conservative-refusal text. Replace the stale readiness annotation below. |
| B-4 | Recommend adoption only as the offline, single-operation proposal. Preserve automatic legacy and mixed-version refusal and require operation-specific authority. |
| B-5 | Recommend adoption of authenticated immutable migration snapshots, exact effective inputs, and managed transactionality. |
| B-6 | Recommend adoption of distinct publication fence and advisory-lock lifetimes and fresh committed-state classification. |
| B-7 | Defer adoption pending attributable authorized Linux persistent reboot, interruption and exact restoration. Keep scope to the unit layout. |
| B-8 | Recommend adoption of UTC identities and three-stage verification with existing historical digests. |
| C | Recommend adoption with the exact applicability paragraph below. Preserve all separate execution prerequisites. |
| D | Revise with the exact added readiness requirement below. Adoption is an owner decision, with the requirements visibly outstanding until satisfied. |

**B-3 replacement readiness annotation**

> Hosted Windows observer retirement and reuse are independently supported on the applicable W16 executable by request sd-20261211-38, run 48729493224, attempts 1 and 2. Preserve prelaunch executable and parent-chain trust, attributable helper retirement before reuse, and conservative refusal whenever identity, visibility, settlement or retirement is indeterminate. Persistent D-8 host and boot identity and formal schedules require their own evidence.

**C replacement applicability paragraph**

> The targeted hosted W16 observation satisfies the remaining applicable hosted Windows lifecycle preparation condition. Actual Windows stalled-copy calibration and native rename remain separate schedule obligations, with each result classified under its own timing, identity and settlement contract. Persistent admission, recording, resume, export and cleanup require separate named authority and attributable results. V-H(6) requires an admitted clone with verified source lineage and distinct guest OS identity. A rebuild may be reported separately under its own schedule. Formal proof eligibility requires the published executable and its applicable dependencies, preserved adverse attempts, and the accepted gate and authorization conditions.

**D add the following readiness requirement**

> Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation.

The unchanged legacy-token reconciliation procedure remains nonoperative pending a named, offline, one-operation decision. Establish independent process/backend/target-I/O evidence and exclusion and publication fence, durable evidence, exact compare-and-set and fresh readback, plus owner or second-operator signoff. Automatic and mixed-version refusal remain operative. Legacy CI prerequisite success carries no legacy-token execution credit.

## 4. Ordinary and guarded regressions

Published head `99aae3369a540a7794a44ed19986c3358f7345fe`, run `48741057031`, raw job summaries independently verified:

| Cell | Job | Product and proof tests | Failures / errors / skipped |
|---|---:|---:|---|
| L16 | 149833145090 | 466 + 411 | 0 / 0 / 0 |
| L18 | 149833144451 | 466 + 411 | 0 / 0 / 0 |
| W16 | 149833144962 | 475 + 411 | 0 / 0 / 0 |
| W18 | 149833144934 | 475 + 411 | 0 / 0 / 0 |
| Total | | **3,526** | **0 / 0 / 0** |

Systemd and WinSW operational checks pass. The total is eight executions above the D4-42 accepted 3,518. Preserve intermediate failing runs `48712530854` (default-owner test premise), `48715005262` (alias interpretation), and `48720024725` (wrapper-log ACL behavior). Preserve earlier green tested executable run `48729493215` and records-run `48735073432`.

Final guarded run `48741056955`: Prepare Windows `149833144873` and Linux `149833144958` each report 603 checks, zero failures. AU-6 legacy `149833144758` and AU-9 guard `149833144961` succeeded. Formal proof `149834029857` and shakedown `149834029813` skipped on this push. The preceding records run `48735073438` succeeded in both preparation jobs, with retained legacy HTTP 429 at `149819916784`. Preserve earlier Central infrastructure failures in `48724150131`, `48729290338` and SD-38 attempt 1. Distinguish the Linux test premise failures in `48724150131` and the Windows installer/log failures from download infrastructure. The successful SD-38 rerun is isolated to the authorized failed-infrastructure retry path.

## 5. Archive reconciliation

The owner original archive under `F:\Claude\GenealogyArchiveSystem\Gate-B-Shakedown-Archive` reconciles to **169 ZIPs and 2,221,943,938 exact bytes**. Recomputed outer digests, lengths and ZIP/member coverage across all cohorts. Cumulative checks cover 2,101 inner ZIP entries, 80 upload manifests and 2,226 listed members. No missing or duplicate identities or byte/digest discrepancy was found. Expiration of hosted copies does not alter preserved original identity.

D4-43 contributes **17 ZIPs, 346,166,330 bytes**, 60 inner entries, eight upload manifests and 128 listed members. The 16 inventory entries total 288,640,585 bytes. The added final-head legacy prerequisite original contributes 57,525,745 bytes. It is artifact `16497819777`, run `48741056955`, head `99aae3369a540a7794a44ed19986c3358f7345fe`, SHA-256 `598a7350a4329c51f2592e07cf94afe2d63fbad6e2814d3f7e985f73de3f81ca`. The owner CSV `D4-43/preservation-D4-43-20261212-040153-086.csv` and GitHub metadata reconcile with the local originals. The final-head artifact has separate provenance, so a records-only push for recursive self-inventory is unnecessary.

| Owner preservation class | Count | Independent disposition |
|---|---:|---|
| ZIP_AND_MANIFEST_MEMBERS_MATCHED | 12 | Verified exact ZIP and described inventory. Credit each by workflow role only. |
| ZIP_VERIFIED_INCOMPLETE_INFRASTRUCTURE_ARTIFACT | 2 | Verified incomplete helper ZIPs. |
| ZIP_VERIFIED_INTERNAL_REVIEW | 3 | Verified incomplete legacy diagnostics. |
 
| Incomplete original | Bytes and SHA-256 | Independent credit |
|---|---|---|
| 16496000365, SD-38 attempt 1 Linux 16 helper | 111,119 · `86ac100c39087e82e577bc9de707b94bad0fb3b4df80723f641b756afee57340` | Seven manifest-covered records, zero inner case payload. Infrastructure preservation only. |
| 16495730923, SD-38 attempt 1 Linux 18 helper | 111,119 · `5002e3f51d03d48988a8f7a7818f8d73070ccea22944edb1f63f3921aecfb50c` | Same seven-member exact classification. |
| 16492425792, run 48724150131 | 2,068 · `37f804631248c01a7f6ee05651ba77c646f10b2f135440b96fa279c7e5e66a71` | Legacy infrastructure diagnostic only. |
| 16493819025, SD-38 attempt 1 | 2,068 · `53aacdd452a73b64b68770cafd35d06934e449449b87cc993b478fba205fea74` | Legacy infrastructure diagnostic only. |
| 16498085998, run 48735073438 | 2,064 · `6431a016df2cd10920497dc0e4550996da6e2b9e376a2fe77c6fb857e3555b14` | Legacy infrastructure diagnostic only. |

Each helper contains ARCHIVE-INVENTORY.csv, ARTIFACTS.md, RUNS.md, the D4-39 through D4-42 retrieval records, and the upload-manifest evidence for those seven members. Each legacy diagnostic holds only an empty SHA256SUMS, a distribution-bootstrap log and legacy artifact instructions. The bootstrap file itself carries no HTTP 429 proof. The attribution comes from workflow history. These three ZIPs have no executable or case credit. The D4-42 infrastructure exception `16424728691` retains its previously verified incomplete disposition.

## 6. All 51 existing findings

Baseline D4-42: 28 closed, 16 partially closed, one open. D4-43 adds six builder findings. The reviewed transitions close GAS-P4-021, 026 and 027 and D4-42-IR-01, plus the six new builder findings. **Existing findings: 38 CLOSED, 13 PARTIALLY CLOSED, 0 OPEN. No previous closure reopened.** Preparation partials retain their already established scope and the applicable remaining conditions in this report.

| Finding | Disposition | Evidence or remainder |
|---|---|---|
| GB-IR-01 | PARTIALLY CLOSED | Hosted lifecycle corrected. Persistent D-8 independent host and boot identity remains. |
| GB-IR-02 | CLOSED | Exact immutable execution and resource corpus unchanged. |
| GB-IR-03 | PARTIALLY CLOSED | Hosted Linux installation accepted. Persistent B-7 reboot and restoration remain. |
| GB-IR-04 | CLOSED | Exact PostgreSQL backend, role and null behavior preserved. |
| GB-IR-05 | CLOSED | F-O attributable settlement and refusal preserved. |
| GB-IR-06 | PARTIALLY CLOSED | Rename preparation evidence preserved. Real stalled-copy and applicable formal evidence remain. |
| GB-IR-07 | CLOSED | Approved AU-6 provenance retained, final legacy build succeeds. |
| GB-IR-08 | CLOSED | Original PID reuse assertion correction preserved. |
| GB-IR-09 | CLOSED | Prior archive closure preserved and cumulative archive reconciled. |
| GB-IR-10 | CLOSED | Original Maven authentication preserved. |
| PREP-001 | PARTIALLY CLOSED | Extraction and hosted lifecycle close. Revised readiness inventory and persistent and copy prerequisites remain. |
| PREP-002 | CLOSED | F-R monotonic t0 unchanged. |
| PREP-003 | CLOSED | Exact committed readback evaluator unchanged. |
| PREP-004 | CLOSED | FileObject and fence identity and POSIX locking preserved. |
| PREP-005 | CLOSED | Pinned Handle controls unchanged. |
| PREP-006 | PARTIALLY CLOSED | Real Windows copy and applicable formal native rename and OD-R5 remain. |
| PREP-007 | PARTIALLY CLOSED | F-O, receiver, transaction/backend, F-R and Windows restoration closures stand. Linux persistent exact restoration remains. |
| PREP-008 | CLOSED | Dispatcher and formal refusal mechanisms preserved. |
| PREP-009 | PARTIALLY CLOSED | Hosted scope verified. Persistent part of GB-IR-01 remains. |
| PREP-010 | CLOSED | FC-02 exact resource admission and migration execution corpus preserved. |
| PREP-011 | PARTIALLY CLOSED | Linux persistent staged services pending. Windows restoration and exact PostgreSQL backend remain closed. |
| GAS-P4-006 | CLOSED | Receiver correction retained. Transfer decision remains separate. |
| GAS-P4-007 | PARTIALLY CLOSED | Nonblocking historical residual. No attributable recurrence found. |
| GAS-P4-008 | PARTIALLY CLOSED | Native descriptor and normal fresh data installation verified. Privileged application directory remainder tracked under D4-43-IR-01. |
| GAS-P4-009 | CLOSED | Native SID replacement remains supported. |
| GAS-P4-010 | CLOSED | Formal eligibility and diagnostic distinctions preserved. |
| GAS-P4-011 | CLOSED | Matrix attribution preserved, including placement. |
| GAS-P4-012 | PARTIALLY CLOSED | Guard and procedures advanced. Actual admission and resource and retention corrections remain. |
| GAS-P4-013 | CLOSED | Fence startup timing correction preserved. |
| GAS-P4-014 | CLOSED | Historical report omission remains resolved. New infrastructure losses are recorded. |
| GAS-P4-015 | CLOSED | Native identity supersedes alias mechanism within reviewed boundary. |
| GAS-P4-016 | CLOSED | Guard compilation correction preserved by final prepares. |
| GAS-P4-017 | PARTIALLY CLOSED | Checkpoint-free approach supported. Strict limits, live admission and Windows clone decision remain. |
| GAS-P4-018 | CLOSED | Placement and read-only negative remain supported. |
| GAS-P4-019 | CLOSED | Resume and reported-state correction preserved. |
| GAS-P4-020 | CLOSED | Drift and exact-state distinctions preserved. |
| FP-IR-01 | PARTIALLY CLOSED | Same-byte host handoff corrected. Actual trust and guest binding, evidence completeness and retention remain. |
| GAS-P4-021 | CLOSED | Final applicable W16 exact protected identities and retirement settled by SD-38. |
| GAS-P4-022 | CLOSED | Actual native descriptor structure and ordinary controls preserved. |
| GAS-P4-023 | CLOSED | Ubuntu rooting and native-profile corrections preserved. |
| GAS-P4-024 | CLOSED | Snapshot re-resolution correction preserved. |
| GAS-P4-025 | CLOSED | Bounded reuse assertion and correction preserved. |
| GAS-P4-026 | CLOSED | Specific default-owner defect resolved for the protected data tree by atomic descriptor and individual-admin discriminator. Application directory has a separate control gap. |
| GAS-P4-027 | CLOSED | SD-38 W16 journal verifies retirement and reuse. |
| D4-42-IR-01 | CLOSED | JDK extractor and safety checks resolve recurrent Windows extraction failure. HTTP 429 remains infrastructure. |
| GAS-P4-028 | CLOSED | Explicit exact service SID Modify restores isolated WinSW log directory. |
| GAS-P4-029 | CLOSED | Windows-path test premises portable. Final Linux guarded prepare passed. |
| GAS-P4-030 | CLOSED | V-H(5)/(6) routes through common request admission. Live persistent schedules remain. |
| GAS-P4-031 | CLOSED | Latest active GUID selection fixes stale cleanup target lookup. Evidence completeness is separate. |
| GAS-P4-032 | CLOSED | Registered saved-state reservation included. Strict limit and inventory error handling are separate. |
| GAS-P4-033 | CLOSED | Source defect corrected. Historical INVALID unchanged, bookkeeping-only. |

## 7. New independent findings

### D4-43-IR-01 · MAJOR · OPEN · Gate B installer readiness

`deploy/windows/install-services.ps1:114–136` creates AppDir with ordinary inheritance and subsequent owner change, or accepts an existing path, then uses it for privileged JAR, WinSW and XML operations. At :131 an existing wrapper is executed before any AppDir trust check. :145–146 grants service read/execute but never establishes the missing native protected-descriptor or parent-chain admission. DataDir preflight does not cover AppDir. A caller-specified app path may be controlled by an ordinary principal even when DataDir passes. This is a source-derived gap under the existing ordinary-principal boundary and does not depend on a trusted administrator racing the operation. The normal default path CI and DataDir test provide their stated scope.

Close by applying supported, read-only native non-reparse ownership and mutation checks to AppDir, its ancestors, and existing files before privileged use. Create supported missing application directories with the protected descriptor at creation, retain exact service read/execute, and test fresh/default-owner, supported reinstall and ordinary-owner/mutable/reparse refusals through the operational installer. Keep the distinction between safe data-tree adoption and application executable trust. This blocks installer transfer or a live stage using the affected installer until corrected.

### D4-43-IR-02 · MAJOR · OPEN · Gate B persistent recording, export and cleanup readiness

`gateb/vm/06-ExportEvidence.ps1:20,54,82` takes the exact expected member set from the same operator invocation that performs the export. `GateBVm.psm1:426–442` accepts descriptor provenance from a matching token and historical same-GUID attachment. It does not demonstrate exact run, operation and authority generation for every expected recorder. `09-Cleanup.ps1:25–42` takes required export labels and external copy path from the caller, inventories exports that exist, and validates the purported evidence commit as 40 hex characters. The authenticated record schema in `PersistentGuard.java:91–102` supplies no independent expected-run or retention contract. An omitted planned recording can escape an otherwise successful completeness check, and authentic retained copies of some exports do not establish all required evidence survived. No actual loss was observed.

Close by binding an owner-approved schedule and retention manifest to the admitted authority, including exact attempt/member identity, VM GUID, relevant authority generation and retention destination. Verify all required recorders and run completion or explicitly authorized deferred status, and attest exact preserved bytes from an independently approved destination. Verify a claimed commit and its relevant content or require an explicit alternative retention receipt. Include missing planned run, mixed generation/provenance and unverified receipt controls. Blocks evidence-bearing recording/export and destructive cleanup. A separately authorized admission-only stage may exclude them.

### D4-43-IR-03 · MAJOR · OPEN · Gate B persistent resource admission

`gateb/src/gateb/guard/PersistentGuard.java:102,320–325` admits owner limits stricter than 140/30. `gateb/vm/GateBVm.psm1:31–73` computes disk and registered-memory growth using enumeration with `SilentlyContinue`, then applies only the fixed 140/30 constants in `Test-GateBAdmission`. A stricter valid record can therefore be admitted but ignored by the transition. Suppressed virtual disk or VM enumeration failures can also result in missing reserve, including for hidden VHDs because growth enumeration omits Force. The separate file-size total cannot substitute for unobserved future growth.

Close by using the strictest authenticated and governing ceilings/floors, assuring complete attributable discovery including registered saved-state and disk capacity, and refusing unclassified inventory errors. Explicit “no VM of that identity” may be permitted where the transition expects absence. Require transition controls for stricter bounds, unreadable/incomplete inventory and hidden supported disks. This blocks storage-changing persistent work. No live breach was observed.

**Totals including new independent findings: 54 findings, 38 CLOSED, 13 PARTIALLY CLOSED, 3 OPEN. Zero previously closed findings reopened.**

## 8. Transfer, owner decisions and next stage

The targeted defects concern installer trust, authorization-to-evidence completeness and resource enforcement. The process, storage backend and publication architecture continue to converge. Centralizing the existing admission checks at the relevant boundaries and freezing a small owner-approved plan is simpler than adding another orchestrator or replacing Architecture C. No new evidence undermines worker-only publication, local native exclusion, process observation with conservative refusal, or independent committed state. Keep the review to the affected controls and entry points.

| Owner decision | Recommendation, dependencies and evidence | Timing and resource implications |
|---|---|---|
| D4-43 disposition | Record REVISIONS REQUIRED with accepted mechanism and evidence boundaries above. | Decide now. |
| Archive acceptance | Accept 169 originals and five explicitly classified D4-43 incompletes with their available credit. | Decide now. Existing storage. |
| Corrective implementation | Authorize a narrow correction for IR-01 through IR-03 with exact evidence and source diffs. | Decide now. Prefer local/synthetic checks, then only affected hosted jobs if needed. |
| GAS-P4-033 | Accept source closure. Observe in next needed filtered run only. | Decide now. No separate hosted dispatch proposed. |
| Revision 4 | Decide item by item against exact reviewed digest and proposed wording. Preserve B-7 deferment. | Governing decision now or later. No execution authority implied. |
| Owner trust channel | Verify protected writers, settings, credential context and approved host client from the owner side. | Next read-only preparation, no live settings changes under this review. |
| Initial provisioning | Define named constrained admission after IR-03 and independent trust verification. Cover IR-01 if installer invoked. | Defer live action. Recompute full-growth ceiling/floor and use one active guest. |
| Enrollment and actual medium | Separately approve enrolled machine identity, verified attachment and actual guest admission of exact inputs. | Defer until provisioning acceptance. Requires approved media, capacity and operator evidence. |
| Recording and resume | Require IR-02 closed, successful actual admission and attributable schedule and generation. Include persistent V-H(5), D-8, B-7 and restoration as applicable. | Defer. One authorized guest and preserved attempt data. |
| Evidence export and cleanup | Require exact completeness and independent byte preservation before any destructive stage. | Defer. Allow external storage and verified retention before cleanup. |
| Windows clone | Defer execution under current limits. Optionally commission bounded design for measured differencing or independently admitted capacity. | Decide planning scope now. No capacity purchase or clone. |
| Windows stalled-copy calibration | Separate real-kernel authority and attributable evidence, including copy timing, interruption and committed-state scope. | Defer. Reserve scratch, ETW, headroom and retention. |
| Transfers | Keep receiver, installer/security, observer, migration and verifier decisions mechanism-specific. Hosted closure can support later review. Transfer as a package remains on hold pending applicable corrections, evidence and owner authority. | No transfer now. |
| AU-9 | Require adopted governing scope where applicable, attributable persistent and real-copy/rename obligations, settled resource and retention decisions, exact executable, and explicit authorization. | Deferred. Guard success is preparation evidence. |

Minimum defensible sequence: accept the archive and hosted scope; authorize the bounded source corrections and read-only trust planning; independently review only affected surfaces; commission admission-only persistent work after readiness; then authorize schedules and preservation transitions individually. Keep Windows clone and real stalled-copy on their own resource and evidence decisions. Formal Gate B follows satisfaction of applicable prerequisites and separate authority.

## 9. Review limits, cost and stop

Evidence comprises local source/diff inspection, preserved original artifact verification and published workflow metadata and selected logs. Builder-report sections bearing on findings were checked against source and available execution evidence. That work did not reproduce every builder-reported intermediate observation. This review did not repeat the entire ordinary or synthetic matrix locally, rerun prior accepted schedules, exercise live Hyper-V, use operative authority or inspect a functioning host credential boundary. Selected installer log detail, synthetic sub-counts and planning inputs are attributed to the builder where used. Archive integrity and event attribution are distinct from execution admissibility and proof completeness. Capacity figures are conditional. No additional paid expenditure was incurred or authorized during the review. The report was saved to the writable Codex outputs directory because the requested F: destination is outside this session's writable roots.

**Gate A ACCEPTED. Architecture C RETAINED with the stated review conditions. AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. Work Package 2 HOLD. Additional paid expenditure NOT AUTHORIZED.**

Review complete. Await the owner’s decision.
