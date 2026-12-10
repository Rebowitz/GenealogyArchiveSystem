# Phase 4 WP1 Gate B: Windows schedule and identity inventory (GAS-P4-021)

| | |
|---|---|
| Status | **BUILDER RECORD**: feasibility branch `phase-4-gate-b-feasibility`. Gate B NOT ACCEPTED; AU-9 NOT AUTHORIZED. Not Gate B evidence. |
| Authority | D4-42 continuation approval (owner, 2026-12-10), Decision 2: bounded restructuring of the Windows hosted harness within FC-04/FC-08, with the exact ADR-0010 service identities, protected placement and preserved concurrency; no wider trusted-SID model, no new privileges, no weaker verification. |
| Finding | GAS-P4-021 (builder-reported, OPEN, MAJOR), related to GAS-P4-018 (harness part). |
| Prepared | 2026-12-10, before the restructuring was made (§13 of the continuation assignment). |

## 1. Supported model (unchanged)

On Windows, the product's trusted-chain rule (`WindowsTrustedChain`, D4-42B) trusts only:
- SYSTEM, Administrators and TrustedInstaller;
- the process's own SID;
- the two ADR-0010 virtual service accounts, `NT SERVICE\GenealogyArchiveWeb` and `NT SERVICE\GenealogyArchiveWorker`.

Their SIDs (`S-1-5-80-…`) derive from the exact service names. The restructuring adds no SID, grant, privilege or exception to this model.

## 2. Inventory before the restructuring

Columns:
- **Roles**: the subjects and their roles.
- **OS / DB identity**: the OS accounts and the database roles used.
- **Live**: the most subjects alive together.
- **Registrations**: the harness service registrations.
- **Fence / staging**: fence contention and staging access.
- **Live-owner observation**: how a live owner is observed.
- **Termination, recovery, restart**: how subjects end and recover.

| Schedule | Roles | OS / DB identity | Live | Registrations (before) | Fence / staging | Live-owner observation | Termination, recovery, restart |
|---|---|---|---|---|---|---|---|
| VH | subjects on 3 accounts, reading host identity | two virtual accounts `GasGatebVhWeb`, `GasGatebVhWorker`; harness admin. No DB. | 1 | one name per account, kept to the end of the item | none / none | n/a | normal exit, confirmed; uninstalled at the end |
| P1 points 1–4 | subject, then an observer that opens it | (subject/observer) Worker/Web, Web/Worker, Worker/admin, admin/admin under `GasGatebP1Web<n>`/`…Worker<n>` (a new name per launch). No DB. | 2 (one of each role) | a new name per launch, all kept to the end of the item | none / none | cross-account process open (the P1 classifier) | subject killed and exit confirmed; dead observation by a new observer |
| P1 points 5–8 | admin subject; observers on admin or service accounts | as above | 2 | as above | none / none | as above | kill, confirmed exit, PID-reuse handling (point 6) |
| P2 points 1, 2, 3, 6 | fence holders on both producer accounts; admin exclusive attempt | `GasGatebFenceWeb<n>`, `GasGatebFenceWorker<n>`; admin. No DB. | 2 producers plus 1 admin | a new name per launch, kept to the end | shared-lock contention between two identities, admin exclusive / none | OS lock view (Handle) | kill, exit, GC and partial-holder variants; confirmed exit |
| P2 points 4, 5, 7, 8, 9 | one producer at a time | `GasGatebFence…`, `GasGatebFenceLink<n>` | 1 plus admin | as above | fence via link/junction (point 9) / none | as above | kill, confirmed exit |
| F-T | harness JVM only (runtime role) | harness admin; runtime and observer roles | 0 | none | none / ScratchApp staging under `%TEMP%` | n/a | n/a |
| F-O | AppSubject receivers, reclaimers and repairers | harness admin (direct children); runtime role | several | none | none / shared ScratchApp staging, volume and cache under `%TEMP%` | E-1 adopted OS-native identity | kill; cross-operation repair; renewal |
| §12.1 A–C | AppSubject subjects | harness admin; runtime role; observer | several | none | none / ScratchApp staging under `%TEMP%` | E-1 | kill |
| Proof 2 (a)–(q) except (f) | writers | harness admin; runtime role | several | none | Java seam stall / ScratchApp staging under `%TEMP%` | E-1 | kill, halt, crash |
| Proof 2 (f) | owner and follower pairs, plus a writer | pairs (`GasGbF2Web…`/`GasGbF2Wrk…`), (`GasGbF2WebB…`/admin), (admin/`GasGbF2WrkB…`), (admin/admin); writer on admin. Runtime role. | 2 plus writer | new names per run; pairs in sequence | none / staging under the harness profile `%TEMP%`, not reachable by the virtual accounts; records in `C:\gateb-work-*` granting **Users and SERVICE Modify** | E-1, cross-account | owner killed, confirmed exit, harness handle released; follower reclaims |
| F-R | renewer, receivers and readbacks, in-process | harness admin; runtime role; observer role | 0 subjects | none | none / ScratchApp staging under `%TEMP%` | n/a | n/a (100 uploads, 5 s period, ≥60 intervals) |
| Proof 1 (b), (e), (c), (d), (l), (m), (h)–(o) | producers and tools | harness admin; admin and runtime roles | 1–2 | none | fence in a temp or work dir / ScratchApp under `%TEMP%` | fence and E-1 | kill, connection loss, recovery |
| Proof 1 (g) | one producer service with a restart policy | virtual `gateb-p1g<sfx>` (not an ADR-0010 name); runtime role | 1 | one, removed in `finally` | fence in `C:\gateb-work-*` (Users and SERVICE Modify) / ScratchApp under `%TEMP%` | fence | killed; the SCM restarts it (negative control); frozen, entry, restoration, restart |
| Proof 1 legacy (k) | legacy web and worker services | **LocalSystem** (trusted), run-unique names; legacy build | 2 | removed in `finally` | legacy staging under `%TEMP%` | legacy token | not an ADR-0010 virtual account; **not affected** |
| Proof 1 installer (g) cases | — | — | — | — | — | — | Linux-only (platform-scoped NOT RUN on Windows); **not affected** |

**Defects found by the inventory:**
1. Virtual-account names outside ADR-0010. Every service-account schedule (VH, P1, P2, Proof 2 (f), Proof 1 (g)) uses them, so their SIDs are untrusted under D4-42B.
2. Broad grants. The shared work, subject and protected directories grant SERVICE (S-1-5-6) and/or Users (S-1-5-32-545). The work directory grants Modify.
3. Staging-dependent schedules place staging under the harness profile temp directory:
   - On a workstation, that chain is refused (other SIDs hold delete).
   - On the hosted runners it is decided by that image's profile ACL, not by a supported installation shape.
   - The virtual accounts cannot reach it at all (Proof 2 (f)).
4. Names are never reused, because registration was renamed around instead of retired. ADR-0010 has exactly one service per name, so the exact names need sequential registration with full retirement.

**ADR-0010 sufficiency.** No Windows schedule needs two live subjects under the same service identity. The most live at once:
- one Web plus one Worker (P1 pairs, P2 shared lock, Proof 2 (f) pairs);
- plus subjects on the harness administrator account (trusted as Administrators, and as the process's own SID).

**ADR-0010 is therefore sufficient for every schedule. No schedule is stopped.**

## 3. Restructured lifecycle (what changed)

| Aspect | After |
|---|---|
| Service identities | `Launcher.Account.windowsVirtual` accepts only `GenealogyArchiveWeb` and `GenealogyArchiveWorker`; any other name throws. VH, P1, P2, Proof 2 (f), Proof 1 (g) and the persistent record tools now use these names. LocalSystem services (legacy) keep run-unique names. |
| Registration | `Launcher.register`: a name already registered by this JVM is reused only when its subject is **confirmed gone by the OS**. The PID must be absent, or reused by a different start; an unknown launch identity does not count. The earlier registration is then **retired**: stopped, uninstalled, and confirmed absent from the SCM (`sc.exe query` returns 1060) within 60 s. Otherwise the launch is refused visibly. A name on the SCM that this JVM did not register is refused as cross-fixture contamination. Every event is journalled (`Launcher.serviceLifecycle()`). |
| Fixture boundary | Each plan item is a fixture. After every item, the Dispatcher calls `Launcher.retireAll()` and confirms neither name is registered. Any residue is recorded as an INVALID `service lifecycle` case of the item. |
| Concurrency | Unchanged within each fixture: P1 subject and observer, the P2 two-identity shared lock, and Proof 2 (f) owner and follower are still live together. Only *sequential* reuse of a name changed. |
| Placement | All per-run directories are under one root, `%ProgramData%\GenealogyArchive\GateB-H-<suffix>`. Each has a complete descriptor written by `icacls /restore` from SDDL. The descriptor carries raw service SIDs, because icacls `/grant` cannot map an unregistered service SID (error 1332, observed locally). Every descriptor has owner Administrators, a protected DACL, and SYSTEM and Administrators full control. Service grants: root RX on this folder only (the installer's DataDir); subjects RX; work M; fence RX; staging M/M; cache web RX, worker M (the installer's shape); scratch volume M/M; wrapper home RX; each wrapper log directory M for its own service only. `ScratchApp` uses this placement on Windows, so every staging-dependent schedule is decided as a supported installation. Linux is unchanged. |
| Grants removed | No Users, Authenticated Users, SERVICE or NETWORK SERVICE grant remains. Any other SID appears only in the negative controls below. |
| Wrapper protection | The WinSW wrapper and its XML are in the protected wrapper home, which the service accounts can read but not modify. They are no longer in the shared work directory. |

## 4. Negative and positive controls (§15)

New case **Proof 2 "(f) ADR-0010 placement controls"** (Windows only; real OS objects, no seam).
- A subject under each ADR-0010 identity, live together, applies the product rule (`StagingArea.verify`) in its own account.
- **Must admit:** the scratch installer-shaped staging, and a second directory of the same shape.
- **Must refuse:**
  - owner BUILTIN\Users;
  - Users Modify;
  - Authenticated Users WRITE_DAC only;
  - a junction to the admitted staging;
  - substitution: the admitted directory renamed away and replaced at the same path by a new directory carrying a Users grant.

**Local builder control (2026-12-10, workstation, harness account only, no service installed):**

| Placement | Decision |
|---|---|
| Installer-shaped staging | ADMITTED |
| Same-shape second directory | ADMITTED |
| Owner BUILTIN\Users | REFUSED: "owner S-1-5-32-545 is not a trusted principal" |
| Users Modify | REFUSED: "untrusted principal S-1-5-32-545 holds add-file/write-data,…,delete" |
| Authenticated Users WRITE_DAC | REFUSED: "untrusted principal S-1-5-11 holds change-permissions" |
| Junction | REFUSED: "is a link or junction" |
| Substitution | REFUSED |

Cleanup removed the root, and removed `%ProgramData%\GenealogyArchive`, which this control had created. The identity-specific decisions need the hosted cells: service registration on this workstation would modify the host, which is not authorized.

The existing controls are preserved unchanged:
- P1 look-alike and startup-interruption controls;
- P2 permission-defect, link and replacement points;
- FC-03 changed-descriptor and replacement tests.

## 5. Assertions preserved

No assertion, bound, workload or outcome rule changed. In particular, all of the following are untouched:
- the F-R workload: 100 uploads, a 5 s period, ≥60 intervals, 4 readback connections;
- the F-O cross-operation repair assertions;
- the P1 classifier controls;
- the P2 shared/exclusive and link refusals;
- the Proof 2 (f) E-1 decisions, including the harness-handle note;
- Proof 1 (g)'s negative control and restoration.

What changed:
- the account names;
- registration retirement;
- directory placement and descriptors;
- the new placement-control case.

## 6. Status

**BUILDER-VERIFIED, pending independent review.** Every Windows schedule passed under the ADR-0010 identities,
including Proof 2 "(f) ADR-0010 placement controls", on W16 (sd-20261210-36, run 48588794848) and W18
(sd-20261210-37, run 48602771369 attempt 2, final code `50041fd`). Defects found and corrected on the way:
- GAS-P4-025: P1 7 assertion text; reuse wait.
- GAS-P4-026: on hosted runners the creator's default owner is its own RID-500 account; the harness now sets owner
  Administrators.
- GAS-P4-027: P1 observers are finished before their name is reused.

Records: `test-evidence/gate-b-shakedown/RETRIEVAL-INVENTORY-D4-42.csv`. NOT GATE B EVIDENCE.
