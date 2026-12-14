# Phase 4 WP1 Gate B execution prerequisites

This supplement governs readiness for the applicable stages in the [Gate B plan](PHASE-4-WP1-GATE-B-PLAN.md#10-owner-decisions-and-authorizations-required-before-execution). The [Architecture C boundary contract](PHASE-4-WP1-ARCHITECTURE-C-BOUNDARY-CONTRACT.md) and accepted ADRs define system behavior, and the Plan defines schedules and authorization. Apply these requirements with those documents. Any conflict or unclear applicability stops the affected activity for owner clarification. This supplement grants no authority and contains no assertion of actual execution or proof credit.

**Execution prerequisites.** Before any formal Gate B execution, and before any persistent operation where
indicated, each of the following is verified and recorded for the exact commit to be executed. A prerequisite that
is not verified is recorded NOT RUN with its reason, and the dependent execution does not start. A successful
shakedown, ordinary CI run or synthetic control does not satisfy a prerequisite unless the prerequisite names it,
and none broadens authority.

1. **Admitted installer ownership (Windows).** Every installation-controlled object the installer creates
   (DataDir, its missing ancestors and every security-relevant child, including staging) is owned by
   Administrators with its complete protected descriptor set at creation. This is verified natively after creation,
   not inferred from a command's success. Existing customer directories and shared ancestors are observed and never
   re-owned. Existing objects the services would refuse are refused before anything is created. The completed tree
   is admitted under the services' own runtime rule, and both ADR-0010 services are observed operating on it
   (upload and staging; worker stop, kill, restart and recovery) on both Windows cells.
2. **Final applicable Windows lifecycle observations.** On each Windows cell, the final observer lifecycle (observer
   identity and account, OS-confirmed retirement before service-identity reuse, affirmative termination) and one
   dependent identity/staging contention schedule were observed at the executable commit, or at a commit with no
   intervening change to those mechanisms.
3. **Successful guarded extraction.** On both operating systems, the guarded preparation compiled and verified the
   Gate B code and ran its self-checks from a Maven distribution:
   - whose archive bytes were authenticated against the approved SHA-256 before extraction;
   - which was extracted by an approved mechanism that rejects unsafe, duplicate, colliding, linked, malformed or
     truncated members into a fresh private destination;
   - whose extracted layout was verified against the admitted archive.

   No external extraction utility is assumed present.
4. **Actual authenticated migration resources.** Migration executes only the authenticated approved corpus bytes
   and effective inputs, from the immutable admitted snapshot, with execution binding verified before `migrate`.
5. **Exact ordinary regression.** The complete ordinary matrix passed at the executable commit with zero failures,
   errors or skips:
   - Linux and Windows, PostgreSQL 16 and 18;
   - the recorded unit and integration counts;
   - packaged smoke;
   - real Linux systemd and Windows WinSW services.

   Every change in counts is explained.
6. **End-to-end authorized medium, guest and execution binding (persistent operations only).** A persistent
   operation starts only when all of the following hold:
   - the host admitted the exact owner-approved record bytes against the owner's digest through the admitted GitHub
     client;
   - the authority medium carries exactly those bytes and a descriptor binding record, generation, stage, guest,
     enrolled machine, digest and expiry;
   - the medium was attached by an attributable, ledgered host action to the identified VM;
   - the guest admitted exactly one matching medium;
   - the executing classes, scripts, JDK and configuration match the record at the point of use;
   - export and cleanup verify that chain before acting.

   Synthetic controls of this chain are not actual host/guest admission. Each actual admission is a separately
   authorized persistent operation.
7. **Retained prerequisites (Revision 2, unchanged):** "Establish effective selected identity in each
   writer/reclaimer and every E-1 subject. Fence-only subjects need not perform timed identity helper startup, but
   scope and mechanism must remain attributable. Require verified distribution, approved AU-6 digests, approved
   migration bytes and Linux effective layout, staging parent protection, settled applicable prerequisites, and
   independently authorised persistent readiness. Record any qualifying missing prerequisites as NOT RUN."
8. **Protected application directories, strict resource admission and persistent evidence binding (D4-44 §50).**
   Before the affected stage, verify protected Windows application executable directories through privileged use, and ensure resource admission applies the stricter of governing and authenticated record limits using a complete, attributable inventory at every storage transition. Before evidence-bearing persistent recording, freeze the authorized schedule, attempt identities, expected members, VM identity and authority generation. Before marking export complete, require exact coverage and verify provenance for every expected record. Before cleanup, reconcile all authorized attempts against independently approved durable preservation receipts and verify the preserved bytes. Actual host identity, guest identity, attached medium and execution inputs require a separately authorized admission observation.

Record future readiness results, adverse attempts and applicable exact commits in the separately maintained feasibility evidence records. Do not change this supplement when an observation changes. Changes to requirements require a governing owner decision. B-7, D-8, AU-7, separate persistent authorities, implementation-transfer holds, and the AU-9 requirement remain applicable as recorded in the Plan and owner decisions.
