# Phase 4 WP1 Gate B — proposed Windows stalled-copy calibration procedure

**Status: PROPOSED (D4-41D adopts this direction conditionally, 2026-12-09). Execution is NOT AUTHORIZED.** It needs a
separate owner decision after the reviewed persistent environment is ready. A later representative product-path
schedule needs a further, separate decision even if this calibration succeeds. No waiver is recommended. If the
mechanism cannot establish the observation below, Windows Proof 2 (g) real stalled copy stays NOT RUN or INCONCLUSIVE.
OD-R5 is unchanged and covers only Windows Proof 2 (b).

## 1. Purpose and the discriminating observation

The calibration must show that the supported product copy path, on local NTFS in an isolated scratch Windows guest,
can have one genuinely pending kernel write. That write must be attributable by request identity and must remain
pending long enough for three things to happen while it is still pending:

1. the live-owner product refusal is observed;
2. termination of the owner is requested;
3. confirmed termination (signaled handle) is distinguished from the request.

Completion or cancellation of that request, the namespace, the bytes and recovery are then observed.

The following do not count and are distinguished explicitly:

- slow aggregate throughput;
- a delayed open (pre-copy);
- a user-space pause;
- a buffered write already accepted by the guest's cache;
- lazy background flushing;
- a completion already queued.

An aligned unbuffered or write-through synchronous write may be used as a calibration control only. It never
substitutes for the product copy path.

## 2. Environment and authority (proposed)

| Item | Proposal |
|---|---|
| Guest | One isolated, disposable Windows guest (a quarantined instance or a clean restored environment, used only after the persistent V-H/D-8 evidence has been exported). Never combined with V-H or D-8 runs. |
| Scratch disk | A dedicated local NTFS data VHDX, **8 GB**, attached to that guest only, holding manufactured bytes only. |
| Trace | A bounded ETW file trace of at most **512 MB**. |
| Resource accounting | Counted by the hard admission of `gateb/vm/README.md` Step 7 (VHDX at its maximum, trace, temporaries, headroom) inside the 140 GB / 30 GB envelope. Admission refuses before any change. |
| Host authority | Existing Hyper-V administration, used only to attach the scratch VHDX and set or remove its per-disk maximum IOPS (`Set-VMHardDiskDrive -MaximumIOPS`). |
| Guest authority | Existing guest administration, used only to start and stop the bounded ETW session. The product runs under its ordinary accounts. |
| Not authorized | A driver, filesystem filter, external dependency or new tool; physical-disk passthrough; host disk suspension; clustered Storage QoS; a network redirector; any host security, network or service change. |
| Authority record | The persistent-preparation record (separate schedule name to be decided) or a dedicated calibration record. Never AU-9. |

## 3. Host preflight (read-only; stop if any item fails)

1. Confirm that this Windows 10 Pro Hyper-V host build accepts a per-disk `MaximumIOPS` on a scratch VHDX attached to a
   Generation 2 guest, and reports it back (`Get-VMHardDiskDrive`). Windows Server documentation is not taken as proof
   of host capability.
2. Confirm that the cap is enforced. With an identical bounded load, compare the guest's measured IOPS with the cap
   off and on. Stop if enforcement is not observed.
3. Confirm the existing tracing tools in the guest (`wpr`, `logman`, `tracerpt`; all OS components). Stop if any is
   missing.
4. Measure the guest's RAM and CPU pressure under load. Measure host disk use for the VHDX, the trace and any
   checkpoint against the ceiling with headroom. Stop on host pressure.

## 4. Calibration runs (bounded)

| Limit | Value |
|---|---|
| Attempts | at most 5 off/on pairs |
| Load | one manufactured 1 GiB file per copy; a fixed competing reader at a fixed queue depth |
| Time | at most 10 minutes per attempt; at most 2 hours in total |
| Trace | at most 512 MB, circular buffer disabled (loss is then visible) |

Each run:

1. Start the ETW session with FileIo (Create, Write, OperationEnd), DiskIo, Process and Thread events. Record the
   trace loss counters.
2. Cap **off**: run the product copy path from a live owner (a manufactured E-1 token) onto the scratch volume.
3. Cap **on** (a calibrated low cap): the same copy under the identical load.
4. Stop the trace and preserve it with its SHA-256 before any analysis.

## 5. Attribution required for credit

All of the following must hold:

- A FileIo Write start and its OperationEnd are matched by IRP or equivalent request identity.
- That request is tied to the file object or path on the scratch volume, the issuing process and thread, the offset
  and the byte count.
- Process and thread events correlate the request with the product copy's owner process.
- Disk-level events are correlated where available.
- The trace loss counters are zero.
- The synchronous API call is distinguished from an asynchronous request that stays pending independently of the
  thread.
- In the cap-on runs, the window between start and OperationEnd is repeatable and long enough for the live-owner
  refusal and the termination request to be observed inside it.
- Confirmed termination (signaled handle) and the completion or cancellation status of that same request are recorded.
- After release, the namespace, the bytes and the attributable recovery are observed.

Credit is refused if any of the following holds:

- correlation is missing;
- buffering completed the caller's write before the witness;
- the request is a delayed open or a background flush;
- no repeatable pending interval exists.

## 6. Stop conditions

Stop at once, preserve the evidence, and report on any of these:

- host pressure;
- influence on an unrelated VHDX;
- unavailable attribution;
- trace loss;
- no repeatable pending interval after the bounded attempts;
- any need for an unapproved facility.

## 7. Evidence and teardown (in this order)

1. Preserve the trace, the run records and the observations, with SHA-256 digests, outside the guest through the
   evidence VHDX egress (`06-ExportEvidence.ps1`).
2. Stop the load and the trace.
3. Shut the guest down.
4. Remove the IOPS cap.
5. Detach the scratch VHDX.
6. Delete only the explicitly approved scratch resources, after verifying the evidence manifest, under the record's
   cleanup authority.
