# Phase 4 WP1 Gate B — noncircular guest enrolment evidence procedure (D4-45 CP-08 §44)

**Status: PREPARED — NOT PERFORMED. Verified with manufactured data only.**
- No enrolment, VM observation, guest command or authority-medium attachment has been performed.
- Nothing here authorizes one. Each step marked *admission-only* runs only under a separately recorded owner authorization naming an admission-only stage.
- AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD. Persistent operations NOT AUTHORIZED.
- Builder-prepared, pending independent review.

## 1. Purpose and the circularity it avoids

A `stage=record` persistent-preparation record names each guest as `<name>|<VM GUID>|<enrolled machine sha256>`. Two
consequences follow:
- The guard admits a guest-side recorder only on the machine whose identifier hashes to that digest.
- The digest is produced by `gateb.identity.MachineDigestMain`, which is read-only, prints only `machine_sha256=<hex>`, never prints the identifier, and needs **no** authority, record or medium.

A transcribed digest alone has no attributable context: it does not show which VM, boot or executable produced it. The
D4-44 independent review therefore requires witnessed, read-only capture **before** the enrolled recording record is
issued.

**Noncircularity.**
- The capture uses only `MachineDigestMain` and operating-system read commands. It never uses a recorder, a `stage=record` record, an authority medium or any class that requires enrolment. A recorder therefore never produces the evidence needed to enrol itself.
- If a separately named admission observation case is later used instead, it must run under `stage=provision` (the empty evidence contract, `schedule_sha256=none`, no recorder privilege) or under an admission-only authorization. It must not depend on any record that already names the guest's digest.

## 2. Inputs fixed before the capture (owner, on the owner device)

1. **Authorization.** The admission-only authorization identity (decision number and digest of its record), naming the guest, the VM and the operator.
2. **Executables.** The exact Gate B build used for the capture: commit, `build_sha256` of the class tree, JDK identity and its digest, as already pinned for the stage.
3. **Trust boundary.** The owner trust-boundary observation file digest (`OWNER-TRUST-…txt`, trust procedure §2).
4. **Witness.** The named operator and the witness. The witness is the owner, or a person the owner names, observing the console or a recording of it.

## 3. Capture (admission-only; read-only; witnessed)

On the **host**, before the guest command:
- the VM name and exact GUID: `Get-VM -Name <name> | Select-Object Name,Id,State,Generation`;
- the attached media: `Get-VMDvdDrive -VMName <name> | Select-Object Path` and `Get-VMHardDiskDrive -VMName <name> | Select-Object Path`. No authority medium may be attached for enrolment;
- the host's own `hostname` and hardware UUID (trust procedure item 7);
- the UTC time.

In the **guest** (console session through the hypervisor console only, no network transfer), in one sequence:
1. **Boot context.**
   - Windows guest: `(Get-CimInstance Win32_OperatingSystem).LastBootUpTime`, the OS installation date and `(Get-CimInstance Win32_ComputerSystem).Name`.
   - Linux guest: `cat /proc/sys/kernel/random/boot_id`, `uptime -s` and `hostname`.
2. **Guest identity.**
   - Windows: `(Get-CimInstance Win32_ComputerSystemProduct).UUID`. This is the BIOS UUID Hyper-V presents, which must correspond to the VM GUID's BIOS GUID recorded on the host.
   - Linux: `cat /sys/class/dmi/id/product_uuid` (root, read-only).
3. **Executable identity.**
   - the SHA-256 of the JDK `java` executable and of the class tree or JAR used;
   - the exact command line about to be run.
4. **Command.** `java -cp <admitted class tree> gateb.identity.MachineDigestMain`. Its whole output is captured: one line, `machine_sha256=<64 hex>`, or a REFUSED line with a non-zero exit.
5. **Timestamp.** The UTC time after the command.

**Rules:**
- **Exact bytes.** The captured bytes are the exact console output, not a re-typed copy. They are taken by console capture, or by writing to a file on a fresh, empty, guest-writable data disk that the host then reads read-only.
- **No interpretation.** The operator does not edit, re-run selectively or interpret the output. A REFUSED output, a second differing digest, or a boot change between steps 1 and 5 ends the capture as NOT ESTABLISHED.

## 4. Enrolment receipt (preserved outside the guest)

The receipt is one UTF-8, LF-terminated file, outside every guest and outside the repository, kept with the owner's
records:

```
GATEB-ENROLMENT-RECEIPT/1
authorization=<decision id>|<authorization record sha256>
owner_trust_observation_sha256=<sha256 of OWNER-TRUST-…txt>
host=<hostname>|<host hardware uuid>
vm=<name>|<VM GUID>|<generation>
vm_media=<attached paths, or none>
guest_identity=<guest BIOS/DMI uuid>
guest_name=<computer name / hostname>
boot=<LastBootUpTime | boot_id>|<boot time>
executable=<java sha256>|<class tree or JAR sha256>|<build commit>
command=<exact command line>
captured_start_utc=<ISO-8601>
captured_end_utc=<ISO-8601>
captured_output_sha256=<sha256 of the exact captured output bytes>
captured_output=<the exact single output line>
machine_sha256=<the 64 hex of the output>
operator=<name>|<SID or account>
witness=<name>
result=ESTABLISHED | NOT ESTABLISHED <reason>
classification=ENROLMENT RECEIPT — ADMISSION OBSERVATION — NOT GATE B EVIDENCE — AUTHORIZES NOTHING
```

Owner checks, on the owner device:
- recompute `captured_output_sha256` from the preserved output bytes;
- check that `machine_sha256` equals the digest inside `captured_output`;
- check that `vm` and `guest_identity` agree with the host observation;
- compute the **receipt digest** (SHA-256 of the receipt file bytes) and record it in the owner's records.

## 5. Use of the receipt

1. **Order.** The receipt is produced, owner-checked and digested **before** any `stage=record` record naming the guest is prepared.
2. **Record.** The owner prepares that record with `guest=<name>|<VM GUID>|<machine_sha256 from the receipt>`, and checks that the GUID and digest are byte-identical to the receipt.
3. **Binding to preserved inputs.** The receipt file and its digest join the owner's independently preserved inputs for every later evidence-bearing schedule of that guest, beside the record bytes, the schedule bytes and the owner trust observation.

   Binding inside the record or schedule format (a field such as `enrolment_receipt_sha256` checked by the guard) is **not implemented**. It is recorded as a deferred obligation, to be decided before evidence-bearing recording. Until then the binding is the owner's preserved-inputs index, and the independent reviewer verifies it.
4. **Change of guest.** A clone, rebuild, reinstallation or a changed VM GUID is a different guest and needs its own receipt (`gateb/vm/README.md`: a clone or rebuild is enrolled separately).

## 6. Refusal conditions

Do not issue a `stage=record` record for the guest, and record NOT ESTABLISHED, when any of the following holds:
- the capture used a recorder, a `stage=record` record or an authority medium;
- the output is REFUSED, malformed, repeated with a different value or not captured as exact bytes;
- the boot changed during the capture;
- the guest identity does not correspond to the VM GUID observed on the host;
- the executable identity differs from the pinned build;
- the receipt digest was not recorded by the owner before the record was prepared;
- the record's guest digest or GUID differs from the receipt.

## 7. Manufactured-data verification (D4-45 CP-08)

A manufactured receipt, built from invented values only (no VM, guest or live machine identifier), was checked with
the owner checks of §4 and the binding check of §5 step 2:
- **Positive.** The matching record line was accepted.
- **Mismatched digest.** A record line with a digest differing in one hex digit was refused.
- **Mismatched GUID.** A record line with another VM GUID was refused.
- **Tampered output.** Altering one byte of the captured output was detected by the output digest.

The manufactured receipt bytes and the results are reproduced in the D4-45 consolidated report's appendix. No live
command was run.
