# CLAUDE.md
## Genealogy Archive System - Agent Operating Instructions v1.1

### Project identity
This project is the **Genealogy Archive System**. Genealogy is its primary purpose and organizing domain. Historical records and related materials are included because they support genealogical research. Do not rename, generalize, or reframe the product as a generic historical-research archive.

### Read this first
You are implementing the Genealogy Archive System. Work from the repository specifications; do not substitute generic genealogy-software assumptions.

### Authority order
1. Archival invariants.
2. `docs/ACCEPTANCE-SPEC.md`.
3. `docs/BUILD-SPEC.md`.
4. The currently approved phase brief (`docs/PHASE-N.md` or `docs/PHASE-N-PLAN.md`) and its `docs/PHASE-N-DECISIONS.md`.
5. Existing implementation details that do not conflict with the above.
6. Implementation convenience.

If genuine ambiguity could change historical semantics, identity, provenance, evidence meaning, preservation behavior, uncertainty, security, portability, or cross-platform behavior, stop and report the design question instead of inventing an answer.

### Mandatory engineering design governance
Before proposing architecture, implementing a phase, or responding to an independent architectural assessment, read and follow `docs/ENGINEERING-DESIGN-INSTRUCTIONS.md` (owner-approved 2026-11-17). It supplements the authority order above without overriding archival invariants or accepted specifications. Apply its mandatory simplicity assessment, two-/three-review convergence escalation triggers, alternative-design comparison, and explicit CONTINUE/SIMPLIFY/RECONSIDER/READY FOR IMPLEMENTATION REVIEW gate. Do not treat passing the next review as the engineering objective. If a convergence trigger fires, stop incremental architectural revisions and report the required reassessment to the owner. Phase 4 WP1's RECONSIDER comparison produced the owner's Architecture C decision (D4-31, 2026-11-17): the WP1 gate is **SIMPLIFY — OWNER APPROVED**. Current WP1 status (see `docs/PHASE-4-DECISIONS.md`): the Architecture C boundary contract is **Gate A ACCEPTED** (D4-33, 2026-11-18); the Gate B feasibility plan `docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 6 is **ACCEPTED** as the governing planning baseline (D4-36, 2026-11-19), and D4-36, not the plan's DRAFT header, is the acceptance record; D4-35 fixes the F-R measurement timebase; D4-37 (2026-11-26) authorizes Gate B **execution preparation** on branch `phase-4-gate-b-feasibility` (AU-3 to AU-7, AU-10), not proof execution (AU-9 NOT AUTHORIZED); D4-38 (non-evidentiary hosted shakedowns), D4-39 (consolidated corrective work) and D4-40 (consolidated final preparation; conditional feasibility-branch approvals D-1…D-9) continue that preparation (transcribed administratively under D4-41G, 2026-12-09); D4-49 (adopted 2026-12-21) governs supervised formal execution on the disposable GitHub-hosted cells (execution-prerequisites supplement Part C) and partial Gate B acceptance, and releases no implementation, AU-9 run, Gate B acceptance, Gate C or WP2 work; D4-50 (approved 2026-12-23) accepts Gate B **in part only** (D4-50A cell-local credits; complete Gate B is **NOT ACCEPTED**; every unaccepted population keeps its fail-closed route, D4-50B/D4-50D) and approves **restricted** Gate C work on `phase-4` within the D4-50H boundary; each Gate C product implementation increment requires its own bounded owner release, and complete Gate C is **NOT ACCEPTED**; D4-52 (adopted 2026-12-31) accepts Gate C **in part, in development scope only** (C1 to C14 and the WP1 closing increment), accepts **WP1 within its development scope** and released **WP2 (People) for development**; D4-46 Assignment 114 (2027-01-01) accepts **WP2 within its development scope** at `eeac1ba` and releases **WP3 (Places) for development** on `phase-4` against disposable databases only. Gate B remains **PARTIALLY ACCEPTED**; AU-9 remains NOT AUTHORIZED; WP3 is **NOT ACCEPTED** (acceptance pending); WP4 and later work packages are **NOT AUTHORIZED**. Every operational activation restriction stays in force: no product integration or activation of Architecture C (D4-51F), and no real archive may use Phase 4 builds without separate owner authorization. Do not infer implementation authorization from this file.

### Mandatory pre-cycle review planning and acceptance gates
Before preparing architectural proposals, correction assignments or responses to independent reviews, read and apply **§10A of `docs/ENGINEERING-DESIGN-INSTRUCTIONS.md`** (owner-approved, adopted 2026-11-18).
- Read the governing review plan and the acceptance criteria of the current gate: A (architectural contract), B (feasibility) or C (implementation).
- Identify whether each finding affects and blocks the current gate. Separate required corrections from deferred work, and record the deferred items with their resolution stage.
- Consolidate related corrections, and apply the round-escalation points.
- Do not revise the governing architecture merely to perfect future implementation or test-harness details.
- Stop and request owner direction when the process requires reassessment.

This supplements, and does not alter, the authority order, the convergence triggers or existing responsibilities.

### v1 hosting requirement
The same application codebase must support independent Archive Instances hosted on **Windows and Linux**. PostgreSQL is authoritative on both. The normal client is a web browser.

Platform-specific code may exist only where genuinely required for installation, service management, filesystem/path handling, permissions, PostgreSQL host integration, or equivalent operating-system concerns. Historical/domain logic and interchange semantics must not fork by operating system.

Persist archival File locations as Storage Volume identity plus portable relative paths. Windows drive letters and POSIX mount roots are installation configuration, never File identity.

Windows and Linux Archive Instances are independent peers. Exchange is deliberate through Transfer Packages and approved exports. **Do not implement live synchronization, cross-site database replication, distributed locking, or continuous bidirectional connectivity in v1.**

### Non-negotiable archival rules
- Permanent identifiers are never reused.
- Preservation originals are immutable after verified ingestion.
- Filename, path, classification, display name, and database row position never constitute historical object identity.
- Incomplete and unresolved historical information is valid.
- Proposed identity never silently becomes Resolved.
- Search, OCR, fuzzy matching, similarity, and automation assist discovery; they do not establish historical truth.
- Parentage is independent of marriage. A shared child does not create marriage or spouse relationships.
- Do not fabricate unknown Persons or intermediate relatives.
- Source Statement, Evidence, Claim, and Conclusion remain distinct.
- Contradictory evidence may coexist.
- Historical dates never gain false precision.
- Absence from the archive alone is not Expected/Absent Evidence.
- File-to-Archival Record is many-to-many.
- Restricted information must not leak through search, direct retrieval, relationship traversal, export, or guessed identifiers.
- When archival integrity is uncertain, fail visibly rather than silently guessing.

### v1 architecture boundary
Use a modular monolith, PostgreSQL, ordinary filesystem-backed managed Storage Volumes, a browser UI, and a lightweight persistent PostgreSQL-backed background-job mechanism.

Do not add microservices, Kubernetes, distributed databases, an authoritative graph database, generic EAV architecture, Elasticsearch/OpenSearch, Redis, Kafka, RabbitMQ, mandatory cloud services, mandatory object storage, event sourcing, blockchain, live site synchronization, real-time collaborative editing, enterprise workflow infrastructure, embedded AI, mandatory GIS, or genomic analysis unless explicitly approved.

### Working method
1. Read this file.
2. Read the currently approved phase brief (`docs/PHASE-N.md` or `docs/PHASE-N-PLAN.md`, highest approved N) and its `docs/PHASE-N-DECISIONS.md`.
3. Read referenced portions of `docs/BUILD-SPEC.md` and `docs/ACCEPTANCE-SPEC.md`.
4. Inspect the existing repository before choosing libraries or adding infrastructure.
5. Implement only the approved phase/task.
6. Add automated tests with implementation.
7. Use Acceptance Specification IDs in test names/comments where practical.
8. Run applicable tests on both supported host platforms when the phase reaches platform behavior.
9. Do not weaken a test to make implementation pass.
10. Do not silently broaden scope or perform unrelated refactoring.

### Required completion report
Write the full report to `docs/PHASE-N-COMPLETION.md` (N = current phase), covering:
1. What was implemented.
2. Schema/migration changes.
3. File/storage behavior affected.
4. Acceptance tests implemented and run.
5. Test results, including Windows/Linux results where applicable.
6. Known limitations.
7. Unresolved specification questions.
8. Deviations from specification.

### Reporting in chat
- Full issue details (severity, cause, fix, status, commit) go in `docs/issues.md`.
- In chat: one line per issue (severity, summary, fixed or not), plus the completion
  report path and the test pass/fail totals per platform.
- Explain in chat, in two or three sentences each: BLOCKING items, unresolved
  specification questions, and deviations from specification. These need an owner decision.
- Audit findings belong to the auditor: record responses and fix commits in the
  `PHASE-N-*CORRECTIONS.md` files, but never alter the finding text. Your own findings
  go in `docs/issues.md`; when both describe the same problem, cross-reference rather than copy.

**Final rule:** Preserve the evidence, preserve the uncertainty, preserve the provenance, preserve the identity, and keep the researcher's ordinary work simple.
