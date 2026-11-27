package gateb.selfcheck;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.Manifest;
import gateb.fr.FrEvaluator;
import gateb.fr.FrEvaluator.Outcome;
import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;
import gateb.fr.FrRecords.Run;
import gateb.fr.FrRecords.XidSample;
import gateb.fr.PerOperationRenewer;
import gateb.guard.Au9Guard;
import gateb.harness.ProcessOracle;
import gateb.identity.MachineIdentifier;
import gateb.identity.ProcessIdentityClassifier;
import gateb.identity.ProcessIdentityClassifier.Classification;
import gateb.identity.StartInstants;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * TEST-ONLY self-checks of harness and prototype DECISION LOGIC on synthetic inputs. This is a non-proof
 * preparation check (D4-37 §8 item 8): it executes no feasibility proof, takes no file lock, starts and kills
 * no subject process, reads no machine identifier, and opens no database connection.
 */
public final class SelfCheck {

    private static int failures;
    private static int checks;

    public static void main(String[] args) throws Exception {
        guard();
        startInstants();
        classifier();
        machineId();
        procStat();
        acceptedInterval();
        frEvaluator();
        evidence();
        System.out.println(checks + " self-checks, " + failures + " failure(s)");
        if (failures > 0) {
            System.exit(1);
        }
    }

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAILED: " + what);
        }
    }

    static void guard() {
        check(!Au9Guard.evaluate(null, "D4-38").authorized(), "guard: absent record refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", null).authorized(), "guard: missing env refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", "D4-39").authorized(), "guard: mismatch refuses");
        check(!Au9Guard.evaluate("decision=D4-38\ndecision=D4-39\n", "D4-38").authorized(), "guard: two decisions refuse");
        check(!Au9Guard.evaluate("decision = D4-38\n", "D4-38").authorized(), "guard: malformed refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", "AUTHORIZED").authorized(), "guard: non-ID env refuses");
        check(Au9Guard.evaluate("# AU-9\ndecision=D4-38\n", "D4-38").authorized(), "guard: matching record and env authorize");
        check(!Au9Guard.evaluate(Path.of(".")).authorized(), "guard: this checkout has no AU-9 record");
    }

    static void startInstants() {
        Instant win = Instant.parse("2026-11-26T12:00:00.1234567Z");       // 100 ns source
        check(StartInstants.canonical(win).equals(Instant.parse("2026-11-26T12:00:00.123456Z")), "canonical truncates to µs");
        Instant lin = Instant.parse("2026-11-26T12:00:00.12Z");            // clock-tick source
        check(StartInstants.canonical(lin).equals(lin), "tick source unchanged");
        check(StartInstants.epochMicros(StartInstants.canonical(win)) == 1795694400123456L, "epoch micros");
        Instant pre = Instant.parse("1969-12-31T23:59:59.9999999Z");
        check(StartInstants.canonical(pre).equals(Instant.parse("1969-12-31T23:59:59.999999Z")), "pre-epoch truncation");
    }

    static void classifier() {
        Instant rec = Instant.parse("2026-11-26T12:00:00.123456Z");
        var absent = new ProcessIdentityClassifier(pid -> Optional.empty());
        var same = new ProcessIdentityClassifier(pid -> Optional.of(Optional.of(Instant.parse("2026-11-26T12:00:00.1234569Z"))));
        var diff = new ProcessIdentityClassifier(pid -> Optional.of(Optional.of(Instant.parse("2026-11-26T12:00:00.123457Z"))));
        var noStart = new ProcessIdentityClassifier(pid -> Optional.of(Optional.empty()));
        var error = new ProcessIdentityClassifier(pid -> { throw new SecurityException("denied"); });
        check(absent.classify(42, rec).classification() == Classification.ABSENT, "classifier absent");
        check(same.classify(42, rec).classification() == Classification.SAME, "classifier same after canonicalisation");
        check(diff.classify(42, rec).classification() == Classification.DIFFERENT, "classifier different");
        check(noStart.classify(42, rec).classification() == Classification.REFUSE, "classifier unavailable start refuses");
        check(error.classify(42, rec).classification() == Classification.REFUSE, "classifier query error refuses");
        check(same.classify(42, Instant.parse("2026-11-26T12:00:00.1234561Z")).classification() == Classification.REFUSE,
                "classifier refuses non-canonical recorded value");
        check(same.classify(0, rec).classification() == Classification.REFUSE, "classifier refuses pid 0");
    }

    static void machineId() {
        String id = "0123456789abcdef0123456789abcdef";
        check(MachineIdentifier.parseLinux("f", id + "\n") instanceof MachineIdentifier.Valid, "machine-id valid");
        check(MachineIdentifier.parseLinux("f", "") instanceof MachineIdentifier.Refused, "machine-id empty refuses");
        check(MachineIdentifier.parseLinux("f", "uninitialized\n") instanceof MachineIdentifier.Refused, "machine-id uninitialized refuses");
        check(MachineIdentifier.parseLinux("f", id.toUpperCase() + "\n") instanceof MachineIdentifier.Refused, "machine-id uppercase refuses");
        check(MachineIdentifier.parseLinux("f", id + "\n\n") instanceof MachineIdentifier.Refused, "machine-id extra line refuses");
        check(MachineIdentifier.parseLinux("f", "0".repeat(32) + "\n") instanceof MachineIdentifier.Refused, "machine-id zero refuses");
        String reg = "\r\nHKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Cryptography\r\n    MachineGuid    REG_SZ    "
                + "6F9619FF-8B86-D011-B42D-00C04FC964FF\r\n\r\n";
        var v = MachineIdentifier.parseRegQuery("r", reg);
        check(v instanceof MachineIdentifier.Valid mv && mv.value().equals("6f9619ff-8b86-d011-b42d-00c04fc964ff"),
                "MachineGuid parsed and canonicalised");
        check(MachineIdentifier.parseRegQuery("r", "    MachineGuid    REG_SZ    \r\n") instanceof MachineIdentifier.Refused,
                "MachineGuid empty refuses");
        check(MachineIdentifier.parseRegQuery("r", "    MachineGuid    REG_SZ    not-a-guid\r\n") instanceof MachineIdentifier.Refused,
                "MachineGuid malformed refuses");
        check(MachineIdentifier.parseRegQuery("r", "ERROR: The system was unable to find the specified registry key")
                instanceof MachineIdentifier.Refused, "MachineGuid missing refuses");
        check(MachineIdentifier.parseRegQuery("r", "    MachineGuid    REG_EXPAND_SZ    6F9619FF-8B86-D011-B42D-00C04FC964FF")
                instanceof MachineIdentifier.Refused, "MachineGuid wrong type refuses");
    }

    static void procStat() {
        String stat = "4242 (java (gas) x) S 1 4242 4242 0 -1 4194560 100 0 0 0 5 3 0 0 20 0 30 0 987654 123 456";
        var id = ProcessOracle.parseLinuxStat(4242, stat);
        check(id.rawStart() == 987654 && id.state() == 'S', "proc stat field 22 with parentheses in comm");
        boolean threw = false;
        try {
            ProcessOracle.parseLinuxStat(4243, stat);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "proc stat pid mismatch rejected");
    }

    static void acceptedInterval() {
        check(PerOperationRenewer.acceptedIntervalMillis(60_000) == 5000, "PT1M -> 5 s (clamped)");
        check(PerOperationRenewer.acceptedIntervalMillis(400) == 200, "lower clamp 200 ms");
        check(PerOperationRenewer.acceptedIntervalMillis(8_000) == 2000, "quarter of timeout");
    }

    // ---- F-R evaluator on synthetic runs -----------------------------------------------------------------

    static final long S = 1_000_000_000L;
    static final long I = 5 * S;

    /** Builds a synthetic run: renewals at the given offsets (ns from t0) for each op, readback lag rb. */
    static Run synth(int ops, int intervals, long[] offsetsPerRenewal, long commitLag, long readbackLag,
                     long readbackDuration, long xidAdvance) {
        List<UUID> opIds = new ArrayList<>();
        for (int i = 0; i < ops; i++) {
            opIds.add(new UUID(0x1000L, i + 1));
        }
        long t0 = 1000 * S;
        List<Renewal> rs = new ArrayList<>();
        List<Readback> rb = new ArrayList<>();
        long seq = 0;
        long xid = 1000;
        long xmin = 500;
        OffsetDateTime base = OffsetDateTime.of(2026, 11, 26, 0, 0, 0, 0, ZoneOffset.UTC);
        XidSample initial = new XidSample(999, t0 - 30 * S, t0 - 30 * S + 1000);
        for (int o = 0; o < ops; o++) {
            // Warm-up renewal before t0, identified before t0.
            List<Long> offs = new ArrayList<>();
            offs.add(-10 * S);
            for (long off : offsetsPerRenewal) {
                offs.add(off);
            }
            for (long off : offs) {
                long begin = t0 + off + o * 1_000_000L;
                long cs = begin + commitLag;
                long cr = cs + 500_000L;
                OffsetDateTime alive = base.plusNanos((++seq) * 1000);
                Renewal w = new Renewal(seq, opIds.get(o), alive, ++xmin, ++xid, 1, 77, "bs", begin, cs, cr, true);
                rs.add(w);
                long send = cr + readbackLag;
                rb.add(new Readback(seq + 1_000_000, opIds.get(o), send, send + readbackDuration, true, opIds.get(o),
                        alive, xmin, 78));
            }
        }
        long last = rb.stream().mapToLong(Readback::completeReceiptNs).max().orElse(t0);
        XidSample fin = new XidSample(999 + xidAdvance, last + S, last + S + 1000);
        return new Run("synthetic", false, ops, opIds, t0, I, intervals, initial, fin, true, true, rs, rb, List.of());
    }

    static long[] fixedRate(int n, long phase) {
        long[] a = new long[n];
        for (int k = 0; k < n; k++) {
            a[k] = k * I + phase;
        }
        return a;
    }

    static void frEvaluator() {
        // Fixed-rate at exactly the interval, aligned so each cycle starts early in each interval: PASS.
        var pass = FrEvaluator.evaluate(synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000));
        check(pass.outcome() == Outcome.PASS, "F-R fixed-rate aligned -> PASS (" + pass.summary() + ")");

        // Fixed-delay drift: spacing 5.2 s, so one interval has no renewal; every renewal has a timely readback.
        long[] drift = new long[60];
        for (int k = 0; k < 60; k++) {
            drift[k] = k * (I + 200_000_000L) + 100_000_000L;
        }
        var fail = FrEvaluator.evaluate(synth(3, 60, drift, 2_000_000L, 1_000_000L, 2_000_000L, 5000));
        check(fail.outcome() == Outcome.FAIL, "F-R fixed-delay drift -> FAIL (" + fail.summary() + ")");

        // Readbacks complete only after the deadline for renewals made near the end of the interval: INCONCLUSIVE.
        var late = FrEvaluator.evaluate(synth(3, 60, fixedRate(60, I - 5_000_000L), 1_000_000L, 1_000_000L,
                10_000_000L, 5000));
        check(late.outcome() == Outcome.INCONCLUSIVE, "F-R late-only readbacks -> INCONCLUSIVE (" + late.summary() + ")");

        // xid advance not below 2^31: INVALID.
        var wrap = FrEvaluator.evaluate(synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L,
                1L << 31));
        check(wrap.outcome() == Outcome.INVALID, "F-R xid no-reuse violated -> INVALID");

        // Fewer than 60 intervals: INVALID.
        var short59 = FrEvaluator.evaluate(synth(3, 59, fixedRate(59, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000));
        check(short59.outcome() == Outcome.INVALID, "F-R 59 intervals -> INVALID");

        // Acceptance-run flag with 3 operations: INVALID (Q-A requires 100).
        Run r = synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        Run acc = new Run(r.runId(), true, r.operationCount(), r.operations(), r.t0Ns(), r.intervalNs(), r.intervals(),
                r.initialSample(), r.finalSample(), true, true, r.renewals(), r.readbacks(), List.of());
        check(FrEvaluator.evaluate(acc).outcome() == Outcome.INVALID, "F-R acceptance run with 3 ops -> INVALID");

        // A readback matching values but sent before the renewal's COMMIT returned does not identify it.
        Run base = synth(1, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        List<Readback> early = new ArrayList<>();
        for (Readback b : base.readbacks()) {
            Renewal w = base.renewals().stream().filter(x -> x.aliveAt().equals(b.returnedAliveAt())).findFirst().orElseThrow();
            long send = w.commitReturnNs() - 1;
            early.add(new Readback(b.seq(), b.operationId(), send, send + 2_000_000L, true, b.returnedOperationId(),
                    b.returnedAliveAt(), b.returnedXmin(), b.backendPid()));
        }
        Run e = new Run("early", false, 1, base.operations(), base.t0Ns(), I, 60, base.initialSample(), base.finalSample(),
                true, true, base.renewals(), early, List.of());
        check(FrEvaluator.evaluate(e).outcome() != Outcome.PASS, "F-R readback before COMMIT return never credits");

        // Corroborative-only data cannot change a PASS; a harness defect makes the run INVALID.
        Run d = new Run("defect", false, 3, pass.creditedRenewalSeqByInterval().keySet().stream().sorted().toList(),
                r.t0Ns(), I, 60, r.initialSample(), r.finalSample(), true, true, r.renewals(), r.readbacks(),
                List.of("operation left RECEIVING for another reason"));
        check(FrEvaluator.evaluate(d).outcome() == Outcome.INVALID, "F-R harness defect -> INVALID");
    }

    static void evidence() throws Exception {
        Path dir = Files.createTempDirectory("gateb-selfcheck");
        try (EvidenceWriter w = new EvidenceWriter(dir.resolve("run"))) {
            w.registerSecret("s3cr3t-pw");
            w.event("connect", Map.of("url", "jdbc:postgresql://localhost:5499/x?password=s3cr3t-pw", "q", "a\"b\n"));
        }
        String text = Files.readString(dir.resolve("run/events.jsonl"));
        check(!text.contains("s3cr3t-pw") && text.contains("[REDACTED]"), "evidence redacts registered secrets");
        check(text.contains("a\\\"b\\n"), "evidence JSON escaping");
        Path m = Manifest.write(dir.resolve("run"));
        String man = Files.readString(m);
        check(man.matches("[0-9a-f]{64}  events\\.jsonl\\n"), "manifest sha256sum format");
    }
}
