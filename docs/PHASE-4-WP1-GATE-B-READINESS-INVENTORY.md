# Phase 4 WP1 — Gate B requirement → runner → assertion → evidence inventory (D4-39 CW-12)

**HARNESS SHAKEDOWN — NOT GATE B EVIDENCE.** The evidence column cites non-evidentiary shakedowns only; the formal
results register ([`PHASE-4-WP1-GATE-B-RESULTS.md`](PHASE-4-WP1-GATE-B-RESULTS.md)) stays NOT RUN. A successful
dispatch or workflow completion is never counted as readiness. Status classes (assignment §18): **IMPL-INSTR**
implemented and adequately instrumented; **IMPL-AWAIT** implemented, awaiting verification; **PARTIAL**; **MISSING**;
**BLOCKED** by a feasibility contradiction (owner decision pending); **DEFERRED** under explicit owner authority.

Evidence runs: sd-15 = run 47278053052 (`6a1a633`), sd-16 = 47281791954 (`65d9725`), sd-17 = 47281851125
(`bfc19b8`), sd-18 = 47285667288 (`1321f57`, regression); sd-19…21 F-O re-runs (see the corrections report §12). Earlier runs: `test-evidence/gate-b-shakedown/RUNS.md`.

| Requirement (plan/contract) | Runner (source) | Assertion basis | Latest shakedown evidence | Status |
|---|---|---|---|---|
| V-H 1–4 machine identity (plan §5.5) | `VhRunner` | each account reads the same value; reg.exe path; format; missing/empty/malformed refuse | sd-18 PASS all cells | IMPL-AWAIT (independent verification) |
| V-H 5–6 persistence, clone | `gateb/vm` procedure + `VhEvaluatorMain` | reboot / restart / OS update stability; clone characterised | none (owner VMs) | DEFERRED (VM work deferred, D4-39 §6) |
| V-R 1–5, N role boundaries (OD-6) | `VrRunner` | admin powers; runtime negatives incl. signalling | sd-18 PASS all cells | IMPL-AWAIT (independent verification) |
| P1 1–3, 5 process identity (§5.1; E-1) | `P1Runner`, `OsProcessIdentity` | live never ABSENT/DIFFERENT; dead never SAME; oracle = OS enumeration | sd-15: baseline FAIL (Linux 5; Windows 1–3, 5); candidate: no unsafe reading on any cell; Linux and Windows-administrator stable across the step; Windows cross-account REFUSE (P1-5 INCONCLUSIVE) | BLOCKED (D-1) |
| P1 4 start round trip | `P1Runner` | canonical start exact through timestamptz | sd-15 PASS all cells | IMPL-INSTR |
| P1 6 PID reuse, real and simulated | `P1Runner` | reused PID never SAME; real reuse achieved | sd-15 PASS all cells, both mechanisms | IMPL-INSTR |
| P2 1–9 installation fence (PREP-004, -005) | `P2Runner` | shared/exclusive semantics, release on exit, identity, links | sd-18 PASS all cells | IMPL-AWAIT (independent verification) |
| F-T nested/outermost | `FtRunner` | refuse before SQL when nested; independent commit | sd-18 PASS all cells | IMPL-AWAIT (independent verification) |
| F-O paths, opposite, renewal, stale-cas, late | `FoRunner`, `FoAnalyzer` | prefix first, ascending uuid; recorded statements | sd-16, 18, 19, 20 PASS | IMPL-AWAIT (independent verification) |
| F-O cross-operation repair (PREP-007 2) | `FoRunner.crossOperationRepair` | complete set, ascending prefix, no Q/U/claim/file change while lower-ordered owner lives; detector controls | INVALID in sd-16, 18, 19, 20 (fixture defects, corrected); no valid observation | PARTIAL |
| F-R acceptance (PREP-002/-003; D4-35; OD-R10) | `FrRunner`, `FrEvaluator` | 100 uploads, 5 s, ≥60 contiguous windows, zero misses, monotonic, committed readback | sd-18 PASS all cells | IMPL-AWAIT (independent verification) |
| Proof 1 (a), (k) legacy producers (AU-6) | `Proof1Services` | entry refused while a legacy producer lives; legacy writes none while OFFLINE | sd-16 PASS all cells | PARTIAL (AU-6 identity policy D-6) |
| Proof 1 (b), (c), (d), (f), (i), (j), (l), (m), (n) | `Proof1Runner`, `Proof1Recovery` | per case (fence, crash points, receipts = OD-5 stand-in) | sd-16 PASS all cells | IMPL-AWAIT |
| Proof 1 (e), (h), (o) migration / bootstrap in doubt | `Proof1Recovery` + commit barrier | backend held alive; classification after exit; history authority | baseline FAIL ×4 (sd-16); candidate PASS ×4 (sd-16) | BLOCKED (D-2) |
| Proof 1 (g) service exclusion | `Proof1Services` | negative control; supported path exact; manual start while excluded | Windows PASS; Linux accepted layout refused; both candidates PASS L16/L18 (sd-16) | BLOCKED on Linux (D-3) |
| Proof 1 NAS-labelled | — | — | NOT RUN | DEFERRED (AU-7) |
| Proof 2 (a), (c), (d), (e), (h)–(o), (q) | `Proof2Runner`, `Proof2Extra` | per case; no effect while the owner lives | sd-15 PASS (Linux all; Windows all except (f)) | IMPL-INSTR |
| Proof 2 (b) local stall | `Proof2Extra` + device-mapper | kernel witness (state D) | Linux PASS; Windows OD-R5 seam INCONCLUSIVE | IMPL-INSTR (Linux); Windows per OD-R5 |
| Proof 2 (f) identity in the token flow | `Proof2Extra.caseF` | no reclaim while the owner lives; reclaim after confirmed exit; controls | baseline: Linux PASS, Windows FAIL; candidate PASS all four cells (sd-15, sd-17) | BLOCKED (D-1) |
| Proof 2 (g) local stall | `Proof2Extra` | stalled copy and rename, late write-back | Linux PASS; Windows NOT RUN | IMPL-INSTR (Linux); Windows BLOCKED (D-5) |
| Proof 2 (p) census unavailable (T-2) | `Proof2Extra.caseP` + probe | unreadable view and hidden-row other-role backend; no privilege | sd-15 PASS all four cells | IMPL-AWAIT (independent verification) |
| Proof 2 (b)/(g) NFS, P3 | — | — | NOT RUN | DEFERRED (AU-7) |
| §12.1 A, B, C | `S121Runner` | prefix/timeout; two reclaim stages; C characterisation (now real staging first use) | sd-16, sd-18 PASS all cells | IMPL-AWAIT |
| GAS-P4-007 (accepted jobs; not a plan item) | `JobLeaseRunner` | one terminal success, no overlapping owner, expiry control | sd-16: 120/120 + control PASS ×4 | investigation (cause of original failure not established) |
