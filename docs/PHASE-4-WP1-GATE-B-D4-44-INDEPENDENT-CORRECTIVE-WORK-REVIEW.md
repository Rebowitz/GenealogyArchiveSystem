# Genealogy Archive System — D4-44 independent corrective work review

Phase 4 · Work Package 1 · Gate B preparation · 2026-12-13

**REVISIONS REQUIRED. Architecture C: RETAIN WITH SPECIFIED CONDITIONS. Engineering continuation: SIMPLIFY the affected preparation boundaries and continue bounded correction.**

The installer protects disjoint application and data trees in the hosted controls. Strict resource arithmetic, the expected-evidence schedule and receipt verification are substantive improvements. There are five actionable preparation gaps: post-admission installer grants, incompatible provisioning and evidence schemas, incomplete authorization-to-evidence reconciliation, cleanup scope, and incomplete transition resource admission. The latter two can affect irreversible operations. Hosted CI and the archive can be accepted within their own scope.

| Package | Disposition |
|---|---|
| CP-01 | PARTIALLY ACCEPTED. AppDir admission and protected installation work in the tested layout. Final rights can differ in an overlapping layout. |
| CP-02 | PARTIALLY ACCEPTED. Canonical authentication and bounded single-generation verification established. Provisioning, evidence continuation and cleanup scope need correction. |
| CP-03 | PARTIALLY ACCEPTED. Strict arithmetic and basic discovery improved. Complete storage identity and transition binding remain outstanding. |
| CP-04 | ACCEPTED. Ordinary and guarded results independently reconciled. |
| CP-05 | ACCEPTED for proposal and read-only procedure preparation, with the documented prerequisites and qualifications below. |
| CP-06 | ACCEPTED for archive and records, with both failed preservation attempts classified and retained. |

## Authority, baseline and method

The working tree was clean on `phase-4-gate-b-feasibility`. Local HEAD and a read-only remote advertisement were `c92786e41b3620961a20f8166cd04ede51022e43`. The start was `99aae3369a540a7794a44ed19986c3358f7345fe`. The six-commit sequence is `03e786a` owner record and prior review, `d8ed67043aec3c5434f91cf999bc8d82c3795271` installer, `48b5583` evidence, `d8be3418ed6397f044fb5c916ddfc85d010a7022` final executable, `86b77f9` proposal/procedures, and `c92786e` records. The last interval changes six documentation and inventory files only. The observed local main divergence was 36 ahead, zero behind its tracking ref and was left in place.

Governing references carried forward are phase-4 `59a1bb4b6494bd41f91f6b387803e4f7b3c72cc1`, Phase 2 `76adf06d53ca4d1af8faa76b61bdbd535c971cac`, accepted Phase 3 `20d68c13bc2f23cb5f0d258aef3ba6bce224a4b4`, contract file baseline `5cfb0b4df6cf244950d6dca52715ffd5c30504b5`, and Revision 6 plan baseline `709da2cc181caf8d3245a29c8bed557a866ebf60`. D4-44 changes neither accepted plan nor boundary contract. The review applies the Gate B preparation scope specified by the assignment, the engineering design guidance §10A and the Windows service identity model of ADR-0010.

Read the ten decision entries at `docs/PHASE-4-DECISIONS.md:709ff`: A accepts the D4-43 verdict and finding baseline, B accepts prior preservation, C–E authorize the three scoped corrections, F limits verification and repeat dispatch, G approves individual proposed wording and defers incorporation, H permits preparation of owner trust inspection only, I retains limits and defers clone/copy, and J retains operational holds. The repository identifies those entries as summaries of the original builder assignment. No separately authenticated full-text original builder assignment was identified among the supplied materials. The explicit requirements in this independent assignment and the recorded decisions govern the review.

Binary Git blob verification: D4-43 independent report **42,910 bytes**, SHA-256 `5e29757ee35b611f2a77751bd0df33f2b8a8a882fc8841e3bbe4ffbbb0e96e62`. External D4-44 builder report **36,311 bytes**, SHA-256 `78d591c71590294016da5644d2d6adcb71f67f8c48f2fc06f00c4f50e4fbfae6`. Methods were read-only Git, source and control inspection, GitHub job/artifact metadata and selected raw logs, and independent Python verification of preserved originals and XML. Operational gaps below are source-derived. No live host trust-boundary or persistent action was performed.

## CP-01 · Windows application trust

`WindowsTrustedChain.java:421ff` admits the existing parent chain from the root with native observations, reparses refused, and SYSTEM, Administrators and TrustedInstaller as the owner/trust set. Service identities are outside this executable trust set. Object identities/descriptors and listings are observed twice. File mutation and relevant ancestor replacement rights, including delete child, are tested. At the volume root the ordinary create carve-out still requires replacement to be refused. The bounded tree walk refuses ambiguous objects and oversized observations. The model relies on administrator quiescence and trusted installer inputs.

`install-services.ps1:91–172` performs the application check before creation, copies or service removal. `service-config.ps1:69ff,127ff` creates protected missing components using native security attributes, creates files under unpredictable CreateNew temporary names with exact DACL and Administrators owner, verifies no reparse, digest and SDDL, then publishes in the same directory and verifies the result. The installer reads and hashes the WinSW bytes it installs, repeats application-tree admission, and verifies the newly written wrapper before running it. The uninstall path uses SCM by fixed service names, with no direct dispatch of an old wrapper. Its SCM stop can notify a service already running, which is distinct from launching an executable. No alternative old-wrapper launch was found. Existing DataDir chain checks, exact web and worker identities and worker-only archival mutation are preserved for the tested layout.

Raw W16 and W18 logs agree across all three ordinary heads. The witness proves execution makes a marker in a scratch positive. Refusals for individual owner, ordinary and service mutation, unsafe parent, AppDir and ancestor reparse, and writable or individually owned wrappers occur before service creation, modifications and marker creation. Fresh installation uses an individual-administrator default-owner discriminator, two protected application directories and five files. Supported reinstall replaces files while existing wrappers are never run for removal. The builder's 17 discriminator lines are accompanied by an additional raw line whose text includes CONTROL. The witness and retained DataDir controls establish the scope of the observations, and normal service stop/recovery succeeds.

**D4-43-IR-01 — PARTIALLY CLOSED, MAJOR, Gate B installer readiness.** `install-services.ps1:91–104,166–195` validates AppDir before the final data grants and has no disjoint-tree check. An existing, otherwise clean, trusted `DataDir\logs` can be selected as AppDir. Observations and file verification precede the explicit service Modify grant to that same directory. This violates the application mutation boundary even with a quiescent administrator and the existing service trust model. No actual mutation was observed. Before installer transfer or applicable live installation, refuse equal and overlapping code/data paths before changes, using normalized and attributable native path identity where needed, and verify final code/ancestor rights after all grants. Add a negative control for overlap with a writable data child and a positive disjoint reinstall. GAS-P4-008 stays partial.

## CP-02 · Evidence schedule, admission and retention

`gateb/PERSISTENT-SCHEDULE.authorization` is a documented operative input path, deliberately absent in this review. `EvidenceSchedule.java:140–264,325–407` requires canonical UTF-8/LF, ordered canonical fields and identities, reserialization, record/generation/baseline and exact schedule digest, known guest identity, recorder, phase, declared member and independent deferral. The record digest comes from the owner channel. The schedule binds the enrolled machine and VM GUID. `PersistentRequests.java:110–148,154–288` derives the recorder from its caller, checks request, build, scripts and JDK through admission, writes CreateNew phase records and requires expected attempt paths. VmIdentityRecord, VmVhRecord, FreezeCli and VhProbe go through this boundary. Freeze's root-owned state is separate. Phase ordering, STATUS, explicit independent deferral, interruption, consecutive attempts and refusal after COMPLETE are implemented. The host verifies a read-only copy from the recorded evidence disk and recomputes the schedule population, independent of caller-supplied expected member arguments. It checks guest, case, recorder and operation at the phase level and correlates attachment descriptor, VM GUID, record digest and generation. Those are material gains.

**D4-43-IR-02 — PARTIALLY CLOSED, MAJOR, evidence-bearing work.** The single-record verifier has no consistent continuation across approved generations. `EvidenceSchedule.java:368–405` requires a higher generation and carries predecessor cases forward. `PersistentRequests.java:218–248` searches attempts under the current schedule root, and `06-ExportEvidence.ps1:57ff` exports only the current root. `EvidenceSchedule.java:651–704` admits only the current schedule/record/generation for every phase. Earlier observations can neither be included under the old identity nor imported as current records, so an authentic prior adverse attempt can be abandoned when the same case is rerun, or retained evidence can block legitimate continuation. Interrupted cleanup reconciliation has the same missing predecessor-evidence linkage. Also, `parseAdmission` and `attempt` accept BUILD_SHA256, SCRIPTS_SHA256 and JDK fields without checking them against the admitted record during export. Checking the guest execution before it starts helps, but the export verifier's claim must be limited to fields it actually validates. Unexpected admission-shaped members are skipped in the member loop. Open-ended maximum attempts cover interleaved gaps once a later attempt exists but cannot prove the newest attempt was ever present. An excluded privileged operator deleting the latest directory is one case. A write interrupted before durable attempt registration can leave no independently attributable adverse attempt as well.

Close with an authenticated predecessor/attempt index or an equivalently small immutable evidence ledger that preserves original record, schedule and attachment identity across separate approvals. Verify exact ordered attempt populations and expected admission fields, including build/script/JDK, and distinguish an independently recorded launch with no terminal result from a genuinely never-started optional attempt. Keep failed, invalid, inconclusive and interrupted outcomes distinct. Verify real recorder-shaped export and successor cases with absent, carried and conflicting attempts using manufactured inputs. Scope or defer successor behavior explicitly if full support is unnecessary for the next bounded stage. Preserve the owner-side durable attempt marker for any claim of completeness. This blocks evidence-bearing scheduling/resume and resultant export, rather than read-only enrollment observation.

### D4-44-IR-01 · BLOCKING · Provision-stage authorization cannot be admitted

`PersistentGuard.java:329–336,447–459` requires `stage=provision` to use `schedules=none`, unprovisioned guests and the authenticated schedule. `EvidenceSchedule.java:226–258,325–364` rejects an empty case list, requires every guest machine to be an enrolled SHA-256, and requires each case's schedule to occur in the record. There is no valid provision-stage combination. This is a source-derived dead end on the operative path, before Hyper-V is involved. Existing passing synthetic outcomes cannot establish admission of this combination. Close by specifying an authenticated stage-specific empty evidence contract or equivalent explicit provision variant with zero recorder privileges. Verify a positive complete authenticated provision-stage admission and negative cases for inserted recording authority and guest invocation. This blocks live admission-only activity.

### D4-44-IR-02 · BLOCKING · Cleanup can delete outside the verified retention population

`gateb/vm/09-Cleanup.ps1:36–57,113–121` derives the verifier population from recorded guests but uses the non-`OnlyVm` branch for global removal. `EvidenceMain.java:105–117` treats a one-guest input as scoped regardless of the caller's intended destructive mode, then verifies exports for that scope alone. Full cleanup recursively removes the whole Evidence tree, without reconciling unrelated or INCOMPLETE export directories with the validated set. This can delete an earlier schedule's still-unpreserved evidence after an authentic receipt covers the current one. Also, the receipt manifest at `EvidenceMain.java:209–246` attests the `exact` tree only. Required sanitized output and other designated preservation material are not byte-verified at the retained destination. The Git path proves a local commit object and exact receipt bytes and checks a local origin URL. This does not prove the commit is durably published on the named repository. The local origin is an assertion and can be independently checked with the approved repository and ref if remote durability is claimed. The owner-channel alternative establishes approval of a digest, and the actual local copy recheck establishes the bytes read, with durability and physical destination identity still requiring independent verification. The authenticated destination is a string outside the nominated workspace spelling. A redirecting mount or ancestor must be refused or independently bound before cleanup.

Close by deriving an explicit deletion plan from the same verified schedule, authoritative receipt, guest GUIDs and enumerated evidence identities. Refuse unexpected and incomplete exports before deletion and preserve out-of-scope trees. Authenticate receipt scope and all required retained members, verify the actual safe destination and its durable independent copy, and require attributable repository membership if claiming Git durability. Cancel without marking cleanup started. Bind interruption reconciliation to the actual prior ledger and retained evidence, and recheck just before mutation. Verify singleton-full versus scoped selection, stale/incomplete extra evidence, missing retained sanitized member, invented origin/commit proof, and interrupted cleanup with manufactured trees. Blocks destructive cleanup and acceptance of its retention contract.

### Enrollment and synthetic control limits

`MachineDigestMain` observes machine identity used for record admission, whereas a transcription alone lacks attributable context. For a later admission-only stage, use witnessed read-only capture of guest output with VM GUID, boot context, command/executable identity and timestamp, preserve exact bytes and an owner-checked digest outside the guest. That evidence should be produced before issuing the enrolled recording record. Before evidence-bearing work, put the enrollment receipt into the independently preserved schedule inputs, or make a separately named admission observation case that has no dependency on a recorder requiring that same enrollment. Avoid the circular requirement to enroll with a recorder that requires enrollment.

`Cp02Controls.java` contains the 30 categories and positive controls. They cover digest/canonical/guest/recorder/phase identity, schedule and prospective supersession, attempt gaps and status, foreign records and media, expected raw and sanitized members, deferral, interrupted evidence and retention receipt, commit and ledger checks. Many call the same Java validators, with manufactured records, directories and Git objects. The 71 increment to 674 per OS is directly observed. Production PowerShell composition, stage-compatible trusted provisioning, old-to-new operational continuation, completeness against a durable launch record, and destructive target equivalence are outside what that count proves. No actual medium attachment, enrolled recorder, export, retention or cleanup occurred.

## CP-03 · Resource admission and clone

`GateBVm.psm1:35–225` parses authenticated limits tied to admitted bytes, operation and expiry. It takes min of permitted ceiling and max of permitted floor and refuses caller attempts to pass weaker values. Decimal byte arithmetic checks 140 GiB (150,323,855,360 bytes) and 30 GiB (32,212,254,720 bytes) independently, includes 5 GiB headroom and refuses more than one active guest. Production enumerates hidden/system files with Force and Stop and rejects reparse, unsupported virtual disk formats, unreadable capacity, unmapped parents and unexpected registered identities. Static and dynamic memory are reserved at configured startup or maximum, and Saved guests are assumed already represented by workspace bytes. Planning reports use governing limits without operative authority. The 25 control categories include 75 checks through the main admission function with query seams; the exact boundary, tampered authority, hidden and incomplete discovery, second active guest and no destructive action on refusal are meaningful. Structural ordering checks are weaker than complete transition tests.

**D4-43-IR-03 — PARTIALLY CLOSED, MAJOR, persistent storage transitions.** Source at `GateBVm.psm1:78–147` checks attached virtual disks but assumes a Saved guest's state is counted without establishing actual configuration, checkpoint and paging locations in that inventory. The root absence and ID-ledger parsing also need to distinguish proven absence from incomplete or malformed observation. `09-Cleanup.ps1:89–102` supplies all currently absent target names as ExpectedAbsent, independent of attributable retirement, then pauses for operator input after admission. The earlier observation can be stale by confirmation. `07-AuthorityMedium.ps1:34–41` creates its directory before resource admission. `08-StartGuest.ps1:20–26` handles Off or restart of Running. Saved state cannot be resumed via this entry point even though the procedure describes resume. Track the exact intended guest and operation at each mutation, establish and count identity-bound state and VM external paths, refuse malformed ledgers/unexplained absence, move authority admission before storage creation, refresh cleanup admission after confirmation, and clarify or implement separately admitted saved-VM resume if required. Add production-path negatives for external saved state, absent active GUID, incomplete discovery, and changed resources between confirmation and mutation. This blocks persistent storage transitions until corrected. Inspection and planning can occur separately.

Scripts 01 folders, 03 provision (80/40 GiB dynamic plus evidence disk and RAM reserve), 05 Linux checkpoint, 06 evidence export (twice evidence capacity), 07 medium (16 MiB), 08 start/restart and 09 cleanup all reference strict admission. Read-only 00/04 do not authorize. F: requires an attributable volume/workspace, no competing writes, approved VM locations/topology and an independent immediate measurement. Admission cannot replace that operating condition. Future scratch, ETW, clone/import and real copy transitions need their own admission and verified transient accounting.

**Planning only.** 118.5 GiB = 127,238,406,144 bytes from 6 media + 80 base + 2 evidence + 18 previously counted + 8 scratch + 0.5 ETW + 4 export. Concurrent extra 6 GiB saved-state reserve gives 124.5 GiB = **133,680,857,088 bytes**. Headroom to ceiling is 15.5 GiB = **16,642,998,272 bytes**. The corresponding phase estimates W1/W2 112 GiB and W3 120.5 GiB are conditional. Available F: free space is measured separately and must preserve 30 GiB after all reserves. Keep 188, 192, 200.5 and 268 GiB full-copy estimates under their original scenario assumptions. The original 19.5 GiB child allowance remains conditional on that original phase and inclusion of all its reserves. If an extra 6 GiB simultaneously applies to the same phase and ceiling, the child allowance drops to **13.5 GiB** before further transient obligations. A measured and enforceable growth bound, protected frozen parent, verified lineage, reserve and free-space floor are required. No clone is established feasible. V-H(6) requires source-derived clone lineage and distinct guest OS identity. A new GUID or rebuild receives its own disposition.

## CP-04 · Ordinary and guarded regression

GitHub reported success in the four jobs of each ordinary matrix. Preserved manufacturer XML was parsed independently across all twelve artifacts. Per matrix the Linux cells total 877 each (466 product + 411 proof), Windows 887 each (476 + 411), **3,528** total with zero failures, errors or skipped tests. Source and raw logs identify the added Windows-only `WindowsInstallerChainAdmissionTest.applicationDirectoryTrustsNeitherTheCallingAccountNorItsEntriesOwners` in both Windows cells, explaining +2 over D4-43. Selected job logs confirm systemd and WinSW graceful service behavior. GitHub metadata, run names and preserved evidence agree. The inventories authorize attempt 1 attribution; the retrieved job wrapper returns latest-attempt jobs.

| Ordinary run | Reviewed head | L16 | L18 | W16 | W18 |
|---|---|---:|---:|---:|---:|
| 48938912739 | d8ed670 | 150518862572 | 150518862695 | 150518862331 | 150518862671 |
| 48942530740 | d8be341 | 150530657099 | 150530656769 | 150530657005 | 150530656945 |
| 48945826795 | c92786e | 150541304609 | 150541303669 | 150541303957 | 150541303883 |

| Guarded run | Windows / Linux prepare jobs | Java per OS | Windows separate PowerShell | AU-6 / AU-9 guard | Shakedown / formal skipped |
|---|---|---:|---|---|---|
| 48938912742 | 150518862493 / 150518862552 | 603 | 23 / 53 / 43 / absent | 150518862390 / 150518862199 | 150519267342 / 150519267784 |
| 48942530758 | 150530657049 / 150530657170 | 674 | 23 / 53 / 44 / 75 | 150530656885 / 150530657075 | 150531213386 / 150531214022 |
| 48945826775 | 150541303425 / 150541303648 | 674 | 23 / 53 / 44 / 75 | 150541303682 / 150541303629 | 150541875685 / 150541875701 |

The four PowerShell categories are FC-06, CP-04, CP-05 and CP-03. They are separate from the Java totals. Raw logs verify zero failures in these categories. Legacy helpers verify build/checksum evidence. The AU-9 guard result supplies no authorization or execution credit. No new shakedown request is in the reviewed interval and the three guarded job sets show skipped shakedowns. The applicable W16 SD-38 observation is the D4-43 build and schedule, not a test of D4-44 overlap or persistent changes. Observer and selected proof mechanisms are preserved across this diff. No dedicated GAS-P4-033 or W16 rerun is justified. Prior diagnostic, INVALID, infrastructure and unexecuted classifications continue as recorded.

## CP-05 · Governing proposal and trust boundary

| Proposal | Exact Git blob identity |
|---|---|
| Rev 4, aca3b0f4e7974096e52226f87ea7a6c6181566f3 | 35,077 bytes · `f2671ee95628801e051f52cdb25ecc456c60f2e5c1e9368ba5fe06ef61fc26c2` |
| Rev 5, 86b77f9 | 43,197 bytes · `024fcafc5fefe0dce65184e382f55a41206466a4e38702a9fc94be77524591a6` |

Compared the Git blobs and checked the three approved paragraphs by exact substring from the review commission. B-3, C and D match verbatim. Diff shows status/provenance, disposition and readiness annotations and the authorized wording. The remaining substantive proposal is preserved. A, B-1, B-2, B-3, B-5, B-6, B-8, C and D carry the approved dispositions, with D-8 still outstanding and B-3/C/D as approved. B-4 is limited to offline single-operation reconciliation. B-7 remains deferred. Separate actual persistent and formal conditions are preserved. Rev 5 is **ready for separate owner consideration as a proposal**. Its D text states conditions that still need to be met. Individual language approval remains distinct from formal governing incorporation.

The legacy procedure diff appends a preservation note. Offline single-operation authority, producer exclusion, durable prestate, exclusive fence and lock order, conservative unknown-COMMIT handling, independent committed readback and actual backend absence, interruption freeze and fresh approval before retry remain. Ended OS boot alone cannot establish remote backend termination. The procedure remains nonoperative.

### Owner trust procedure, all 14 items

| Item | Assessment before use |
|---|---|
| 1 Repository | Pin numeric repository ID and owner type in addition to name. Redact remotes containing embedded credentials. |
| 2 Variable channel | Repository REST path matches the guard. Names/timestamps suffice here. Owner independently associates a later value with the approved digest. |
| 3 Writers | Collaborators, invitations and UI grants are useful inputs. Expand groups and any custom roles, inherited rights and app installations/token grants. No single variable REST query provides a complete writer inventory. |
| 4 Administration | Distinguish personal and organization ownership. Paginate and independently inspect delegated administration, including organization policy where applicable. |
| 5 Approval | Record independently controlled owner approval device and named host operators. A written statement alone does not remove credential capability. |
| 6 Login | Check admitted client and GitHub login using the same sanitized process context. Fine-grained UI permissions supplement scope display. |
| 7 Operators | Names, UUID and SID support attribution. Resolve nested or domain groups and delegated rights. |
| 8 Client | Check exact protected image, signature and digest independently. Compare to an authenticated upstream artifact if applicable. Inspect the chain before invoking even the version command. |
| 9 Chain | Native owner/DACL and reparse inspection is appropriate. Record inherited mutation, delete-child, replacement and actual path rules. |
| 10 Configuration | Record selected safe settings and host names only, with credential presence as a Boolean. Confirm actual guard config root. Avoid verbatim capture of arbitrary config values. |
| 11 Overrides | Names-only environment inspection is safe. Compare complete relevant options to the actual guard and include process provenance. |
| 12 Separation | Determine actual Variables read/write ability and who can obtain the host credential. Require owner's own authenticated receipt approval. |
| 13 Evidence | Store sanitized commands/observations externally with exact digest. A blanket verbatim redirection can leak credentials through a URL or config entry. |
| 14 Refusal | Missing authority or incomplete principal enumeration stays unresolved. Use NOT APPLICABLE only with attributable reason for conditional organization checks. |

The procedure expressly excludes printing `hosts.yml`, `gh auth token` and `--show-token`. Before performing it, tighten output capture for items 1 and 10 and run executable-chain checks before execution. GitHub documents different fine-grained **Variables read** and **Variables write** permissions and token-type differences. App/OAuth grants and organization role and access policy require distinct inspection. These capabilities support the procedure's limitation and a narrow read-only credential option. [GitHub Actions variables REST documentation](https://docs.github.com/en/rest/actions/variables) · [GitHub organization app policy](https://docs.github.com/en/organizations/managing-programmatic-access-to-your-organization/limiting-oauth-app-and-github-app-access-requests-and-installations) · [GitHub Apps and OAuth distinctions](https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/differences-between-github-apps-and-oauth-apps)

The present D4-44 model trusts the owner and approved host administration. Procedural separation can support owner-operated admission-only work if the verified boundary matches that model, after engineering defects close and under a separate decision. If independent operators can use an owner write-capable credential, read-only inspection reveals a material gap and cannot establish independent approval. For evidence and retention, prefer an owner-associated fine-grained invocation credential able only to read the nominated variables and perform required identity reads, with owner approval from a different credential/device. Verify compatibility with the guard, and consider a narrowly approved alternate mechanism only if necessary. Require established technical separation or an explicit owner-operated boundary with demonstrated exclusive credential custody before trusting independent retention approval for destructive cleanup. No settings, permissions, or credentials were examined or changed.

## CP-06 · Independent archive reconciliation

Read-only census: **184 original ZIPs, 2,404,000,446 bytes**. The accepted prior 169 and 2,221,943,938 bytes are preserved. No reason was found to reread all prior internal members. Five D4-43 incomplete originals (16496000365, 16495730923, 16492425792, 16493819025, 16498085998) and the D4-42 exception 16424728691 keep their classifications.

Independently recomputed all fifteen D4-44 outer SHA-256s and lengths against the ten inventory rows and five §29A rows. GitHub metadata agrees on ID, size and digest. CRC decompression, path/case checks, name uniqueness, checksum member identification, and XML parse succeeded. There were **3 legacy helpers, 12 ordinary report artifacts, 182,056,508 bytes, six inner checksum entries, 2,088 ordinary report members, 1,008 testsuite XML files**. The three helpers contain two checksum entries each, no Gate B upload manifest, and eight readable members each (two legacy JARs, two resolved inputs, two bootstrap logs, one checksum file and one instructions entry). Ordinary reports have no required Gate B upload manifest. Counts omit directory entries. Gate B proof credit is absent for this entire cohort.

| Run | Artifact IDs | Attribution |
|---|---|---|
| 48938912739 | 16601598034, 16601369446, 16603176994, 16602921639 | L16, L18, W16, W18 |
| 48938912742 | 16600154921 | AU-6 helper |
| 48942530740 | 16603766899, 16603920433, 16603419690, 16604232523 | L16, L18, W16, W18 |
| 48942530758 | 16603680294 | AU-6 helper |
| 48945826795 | 16604712526, 16605680287, 16605498395, 16605089769 | Published-head L16, L18, W16, W18 |
| 48945826775 | 16604990142 | Published-head AU-6 helper |

Five supplementary Artifacts total **60,681,572 bytes**. The retained builder report and GitHub per-run provenance suffice with the committed inventory, without a recursive records commit. `preservation-D4-44-20261213-060107-241.csv` has fifteen successes (3 ZIP_AND_MANIFEST_MEMBERS_MATCHED and 12 ZIP_VERIFIED_CI_REPORTS). Both `preservation-D4-44-20261212-154329-879.csv` and a second history `preservation-D4-44-20261213-055501-624.csv` record one ERROR and five METADATA_ERROR rows. The two corresponding retained partials for 16600154921 are **20,447,232** and **53,641,216** bytes. Neither counts as an original. The precise failure cause is unestablished. The reports saying owner preservation had not occurred predate the successful preservation record.

## All 54 preexisting findings

Starting point **38 closed / 13 partial / 3 open**. The three mapped original findings advance to partial with the remaining requirements above. No prior closure reopens. Existing findings close at **38 closed / 16 partial / 0 open**. Including D4-44-IR-01 and D4-44-IR-02 gives **56 findings: 38 CLOSED / 16 PARTIALLY CLOSED / 2 OPEN**.

| Finding | D4-44 disposition | Basis or remaining obligation |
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
| PREP-001 | PARTIALLY CLOSED | Hosted prerequisites and archive supported. Persistent preparation corrections, separate owner decisions and formal requirements remain. |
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
| GAS-P4-008 | PARTIALLY CLOSED | AppDir negatives and standard layout accepted. Overlap remains under IR-01. |
| GAS-P4-009 | CLOSED | Native SID replacement remains supported. |
| GAS-P4-010 | CLOSED | Formal eligibility and diagnostic distinctions preserved. |
| GAS-P4-011 | CLOSED | Matrix attribution preserved, including placement. |
| GAS-P4-012 | PARTIALLY CLOSED | Stage compatibility, evidence continuation, resource enforcement and actual admission remain. |
| GAS-P4-013 | CLOSED | Fence startup timing correction preserved. |
| GAS-P4-014 | CLOSED | Historical report omission remains resolved. New infrastructure losses are recorded. |
| GAS-P4-015 | CLOSED | Native identity supersedes alias mechanism within reviewed boundary. |
| GAS-P4-016 | CLOSED | Guard compilation correction preserved by final prepares. |
| GAS-P4-017 | PARTIALLY CLOSED | Strict arithmetic accepted. Storage transition closure, actual admission and clone resource decision remain. |
| GAS-P4-018 | CLOSED | Placement and read-only negative remain supported. |
| GAS-P4-019 | CLOSED | Resume and reported-state correction preserved. |
| GAS-P4-020 | CLOSED | Drift and exact-state distinctions preserved. |
| FP-IR-01 | PARTIALLY CLOSED | Same-byte authority binding retained. Live trust and medium, evidence continuation and retention scope remain. |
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
| D4-43-IR-01 | PARTIALLY CLOSED | Verified protected installation in hosted disjoint layouts. Final ACL invariant on overlapping paths remains. |
| D4-43-IR-02 | PARTIALLY CLOSED | Digest-bound expected schedule and receipt accepted as mechanisms. Compatible admission, continuation and verified retention/cleanup population remain. |
| D4-43-IR-03 | PARTIALLY CLOSED | Strict byte limits and basic discovery corrected. Actual storage identity, expected absence and adjacent transition admission remain. |

## Persistent readiness, owner decisions and continuation

| Readiness class | Established and remaining | Owner/authority and affected stage |
|---|---|---|
| 1 Mechanisms | AppDir normal flow, digest-bound schedule and strict arithmetic are useful. Original partials and two new findings govern readiness. | Builder needs bounded corrective authority. Initial operational admission blocked by the provision-stage defect and affected resource/installer controls. |
| 2 Synthetic checks | Java 674/0 per OS and CP-03 75/0 Windows. Fixtures and structural checks omit cross-phase paths noted above. | Builder/reviewer use focused manufactured controls under a future correction. No new broad hosted schedule is necessary. |
| 3 Owner trust | Procedure prepared, live principal/credential/host and independent approval boundary unverified. | Owner verification and documented credential decision before operative approval. |
| 4 Actual host/guest | No live host capacity, VM, enrolled digest, boot, medium or point-of-use executable observation. | Operator only under named admission authority after corrections and trust verification. Witness exact media, resource inventory, VM GUID and machine digest and medium inputs. |
| 5 Persistent behavior | V-H(5/6), D-8, old tokens, affirmative termination, PID reuse, Linux masks and exact unit restore, interrupted entry/rollback, manual and dependency-start refusal, positive restart, B-7, recording and resume, exact evidence/export/retention and scoped cleanup remain unexecuted. | Authorize separate schedules and transitions after actual admission. Require retained results from each applicable schedule. |
| 6 Future authority | Admission, recording, retention approval, cleanup, clone, real native rename/copy and formal proof remain separately scoped. | Owner decisions in that order where dependencies apply. AU-7 NFS remains deferred. |

Prioritize these decisions:

1. **Now** accept hosted and archive reconciliation, keep D4-44 at REVISIONS REQUIRED, and commission one bounded correction addressing original partials and the two blockers. Simplify around a stage-specific authenticated provision format, single frozen population/deletion scope, and one adjacent inventory check per transition. Tests of whole production compositions are more discriminating than additional isolated Boolean controls. No paid usage or broad redispatch is needed for the review recommendation.
2. **Now or separately** consider formal incorporation of Rev 5 exactly as the owner approved, preserving B-7 deferral, D-8 and all execution holds. Adoption is a governing action separate from readiness and remains deferred until an explicit decision. No need to decide the individual language again.
3. **Before admission** perform the read-only owner trust inspection and record exact host/credential decision. Require durable, witnessed enrollment output as described above. After source corrections, independent verification and resource assumptions, consider named **admission-only** authority for host/guest, approved media, enrollment and actual authority-medium admission. Exclude evidence-bearing recording and destructive cleanup from that authority.
4. **Before recording** freeze the exact attempts, predecessor identities and enrollment evidence with the authenticated schedule. Establish the relevant independent approval boundary and obtain separate recording/resume authority after actual admission. Verify export and durable retention separately. Allow cleanup only for an explicitly verified deletion scope and independent preservation receipt, under its own decision.
5. **Defer** Windows clone and real stalled-copy calibration under D4-44I. Retain the measured frozen-parent alternative and the requirement to establish resource bounds before seeking its execution authority. Treat native rename and stalled-copy as separate real-kernel obligations. Retain formal execution and AU-7 NFS prerequisites and all implementation-transfer holds.

D4-43 and D4-44 show progress in hosted protection and evidence custody. Repeated structural findings concern composition of adjunct preparation controls, including authorization incompatibility and mismatched destructive scope. They justify a concentrated complexity review now. Prefer a single admitted transition and one immutable verified population through mutation over additional independent validators or another framework. Neither review identifies a contradiction in Architecture C's native process, exclusion, committed-state or worker-only publication design. Migration snapshot/authentication, existing service restoration scope and conservative legacy handling are preserved. No new dependency or framework appears in the reviewed diff. Continue the small corrections under Architecture C. Escalate the preparation-control design if the next bounded review still cannot establish stage and scope invariants.

## Limitations, expenditure and stop

The review did not replay the entire matrix or reproduce source-derived gaps with an operative Windows installer or Hyper-V. It inspected control design and preserved evidence, and independently reproduced archive inventory, binary identity, and XML verification. No claim is made about actual host capacity, GitHub credential custody, persistent evidence completeness, physical destination durability, or guest outcomes. The repository remained unchanged in this review. No implementation, dispatch, authorization, VM, export, cleanup, calibration, clone, legacy execution or transfer was performed. Additional paid expenditure **$0**.

The report is saved in the writable Codex outputs directory because the preferred F: directory is outside this session's writable roots.

**Gate A ACCEPTED · Architecture C RETAINED WITH SPECIFIED CONDITIONS · AU-9 NOT AUTHORIZED · Gate B UNACCEPTED · Gate C NOT AUTHORIZED · Work Package 2 HOLD · Implementation transfer DEFERRED · Persistent operations NOT AUTHORIZED · Revision 5 PROPOSED — NOT ADOPTED · Additional paid expenditure NOT AUTHORIZED.**

Review complete. Await the project owner's next instruction.
