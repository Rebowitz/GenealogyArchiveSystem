package gateb.selfcheck;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.Manifest;
import gateb.fence.FileIdentity;
import gateb.fr.FrEvaluator;
import gateb.fr.FrEvaluator.Outcome;
import gateb.fr.FrRecords.CommitOutcome;
import gateb.fr.FrRecords.Readback;
import gateb.fr.FrRecords.Renewal;
import gateb.fr.FrRecords.Run;
import gateb.fr.FrRecords.XidSample;
import gateb.fr.FrT0Rule;
import gateb.fr.PerOperationRenewer;
import gateb.guard.Au9Guard;
import gateb.guard.ShakedownGuard;
import gateb.run.RunMode;
import gateb.harness.ProcessOracle;
import gateb.identity.MachineIdentifier;
import gateb.identity.ProcessIdentityClassifier;
import gateb.identity.ProcessIdentityClassifier.Classification;
import gateb.identity.StartInstants;
import gateb.maint.ServiceConfig;
import gateb.maint.ServiceFreeze;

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
        shakedownSeparation();
        serviceFreeze();
        vhEvaluator();
        foAnalyzer();
        startInstants();
        classifier();
        candidateIdentity();
        machineId();
        procStat();
        acceptedInterval();
        frEvaluator();
        evidence();
        fenceIdentity();
        approvedExecutables();
        System.out.println(checks + " self-checks, " + failures + " failure(s)");
        if (failures > 0) {
            System.exit(1);
        }
    }

    /**
     * D4-40 FP-08 (D-6): the approved-digest map refuses missing, tampered and swapped artifacts and a malformed map, on
     * synthetic files in a temporary directory (no legacy executable is built or launched).
     */
    static void approvedExecutables() throws Exception {
        String a = "c494d6ac36e0930d56944d43762b1ffe138a1b6c";
        String b = "9eb66ea8dc3595e131efa138258d8bd4288dae0d";
        Path dir = Files.createTempDirectory("gateb-selfcheck-au6");
        try {
            Path ja = dir.resolve("genealogy-archive-phase3-accepted-c494d6a.jar");
            Path jb = dir.resolve("genealogy-archive-phase4-legacy-9eb66ea.jar");
            Files.writeString(ja, "phase3 synthetic bytes");
            Files.writeString(jb, "phase4 synthetic bytes");
            String map = "# synthetic\n" + a + " " + ja.getFileName() + " " + gateb.legacy.ApprovedExecutables.sha256(ja) + "\n"
                    + b + " " + jb.getFileName() + " " + gateb.legacy.ApprovedExecutables.sha256(jb) + "\n";
            var approved = gateb.legacy.ApprovedExecutables.parse(map);
            check(gateb.legacy.ApprovedExecutables.verifyDirectory(approved, dir).size() == 2, "AU-6: approved artifacts verify");
            check(refused(() -> gateb.legacy.ApprovedExecutables.parse(map.replace(" " + jb.getFileName(), " genealogy-archive-x-0000000.jar"))),
                    "AU-6: a map line whose artifact name does not carry its source commit refuses");
            check(refused(() -> gateb.legacy.ApprovedExecutables.parse(map + map.lines().skip(1).findFirst().orElseThrow() + "\n")),
                    "AU-6: a duplicate approved artifact refuses");
            check(refused(() -> gateb.legacy.ApprovedExecutables.parse("# nothing\n")), "AU-6: an empty map refuses");
            check(refused(() -> gateb.legacy.ApprovedExecutables.requireApproved(approved, "genealogy-archive-other-1234567.jar", ja)),
                    "AU-6: an unapproved artifact name refuses");
            // Swapped: each file carries the other's bytes.
            byte[] x = Files.readAllBytes(ja);
            Files.write(ja, Files.readAllBytes(jb));
            Files.write(jb, x);
            check(refused(() -> gateb.legacy.ApprovedExecutables.verifyDirectory(approved, dir)), "AU-6: swapped artifacts refuse");
            Files.write(jb, Files.readAllBytes(ja));
            Files.writeString(ja, "phase3 synthetic bytes");
            // Tampered: one byte appended.
            Files.writeString(jb, "phase4 synthetic bytes!");
            check(refused(() -> gateb.legacy.ApprovedExecutables.requireApproved(approved, jb.getFileName().toString(), jb)),
                    "AU-6: a tampered artifact refuses before launch");
            Files.delete(jb);
            check(refused(() -> gateb.legacy.ApprovedExecutables.verifyDirectory(approved, dir)), "AU-6: a missing artifact refuses");
        } finally {
            try (var s = Files.list(dir)) {
                for (Path p : s.toList()) {
                    Files.deleteIfExists(p);
                }
            }
            Files.deleteIfExists(dir);
        }
    }

    interface Refusable {
        void run() throws Exception;
    }

    static boolean refused(Refusable r) {
        try {
            r.run();
            return false;
        } catch (gateb.legacy.ApprovedExecutables.PrerequisiteFailed e) {
            return true;
        } catch (Exception e) {
            return false;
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

    /** D4-38: the shakedown authorization is separate from AU-9 and cannot satisfy it. */
    static void shakedownSeparation() {
        String ok = "authorization=D4-38\nlabel=" + ShakedownGuard.LABEL + "\nrequest=sd-0001\n";
        check(ShakedownGuard.evaluate(ok, "sd-0001").authorized(), "shakedown: well-formed request with matching variable invoked");
        check(!ShakedownGuard.evaluate(ok, null).authorized(), "shakedown: refused without the workflow variable (ordinary push)");
        check(!ShakedownGuard.evaluate(ok, "sd-0002").authorized(), "shakedown: refused on a mismatching request");
        check(!ShakedownGuard.evaluate(null, "sd-0001").authorized(), "shakedown: refused without the record");
        check(!ShakedownGuard.evaluate(ok.replace("D4-38", "D4-37"), "sd-0001").authorized(), "shakedown: refused under another decision");
        check(!ShakedownGuard.evaluate(ok.replace("label=", "label=x"), "sd-0001").authorized(), "shakedown: refused without the exact label");
        check(!ShakedownGuard.evaluate(ok + "request=sd-0003\n", "sd-0001").authorized(), "shakedown: refused with two requests");
        check(!ShakedownGuard.evaluate("decision=D4-38\n" + ok, "sd-0001").authorized(), "shakedown: refused when the record carries an AU-9 decision line");
        // The shakedown record and variable can never satisfy AU-9, whatever value the AU-9 variable holds.
        check(!Au9Guard.evaluate(ok, "D4-38").authorized(), "AU-9 refuses the shakedown record (decision D4-38 in variable)");
        check(!Au9Guard.evaluate(ok, "sd-0001").authorized(), "AU-9 refuses the shakedown record (request in variable)");
        check(!Au9Guard.RECORD.equals(ShakedownGuard.RECORD) && !Au9Guard.ENV.equals(ShakedownGuard.ENV),
                "AU-9 and shakedown use different records and variables");
        check(!ShakedownGuard.evaluate(Path.of(".")).authorized(), "shakedown: this checkout with no variable is not invoked");
        for (RunMode.Outcome o : RunMode.Outcome.values()) {
            String w = RunMode.wording(RunMode.Kind.SHAKEDOWN, o);
            check(w.startsWith("OBSERVED-") && !w.equals(o.name()), "shakedown wording is an observation: " + w);
        }
        check(RunMode.evidenceRoot(RunMode.Kind.SHAKEDOWN).equals("test-evidence/gate-b-shakedown")
                && !RunMode.evidenceRoot(RunMode.Kind.SHAKEDOWN).startsWith(RunMode.PROOF_ROOT + "/"),
                "shakedown records are kept outside test-evidence/gate-b/");
    }

    /** GAS-GB-PREP-007 limitation 6: the recorded pre-freeze configuration is restored and verified, never a substitute. */
    static void serviceFreeze() throws Exception {
        String qc = "SERVICE_NAME: W\n        TYPE               : 10  WIN32_OWN_PROCESS\n"
                + "        START_TYPE         : 2   AUTO_START  (DELAYED)\n";
        String qf = "SERVICE_NAME: W\n        RESET_PERIOD (in seconds)    : 3600\n        REBOOT_MESSAGE               :\n"
                + "        COMMAND_LINE                 :\n        FAILURE_ACTIONS              : RESTART -- Delay = 5000 milliseconds.\n"
                + "                                       RESTART -- Delay = 60000 milliseconds.\n";
        String qff = "SERVICE_NAME: W\n        FAILURE_ACTIONS_ON_NONCRASH_FAILURES: TRUE\n";
        ServiceConfig.Parsed w = ServiceConfig.parseWindows("W", qc, qf, qff, "        STATE              : 4  RUNNING\n");
        check(w.ok() && w.config().values().get("start").equals("delayed-auto") && w.config().values().get("reset").equals("3600")
                && w.config().actions().equals(List.of("restart/5000", "restart/60000"))
                && w.config().values().get("failureflag").equals("1"), "service config: Windows parse");
        check(w.config().restoreCommands().get(1).equals(List.of("sc.exe", "failure", "W", "reset=", "3600", "actions=",
                "restart/5000/restart/60000")), "service config: Windows restore re-applies the recorded actions");
        check(ServiceConfig.decode(w.config().encode()).equals(w.config()), "service config: encode/decode round trip");
        check(!ServiceConfig.parseWindows("W", qc, qf.replace("COMMAND_LINE                 :",
                "COMMAND_LINE                 : C:\\x.cmd"), qff, "").ok(), "service config: a failure command line refuses");
        check(!ServiceConfig.parseWindows("W", "garbage", qf, qff, "").ok(), "service config: unparseable start type refuses");
        ServiceConfig.Parsed l = ServiceConfig.parseSystemd("u.service", "UnitFileState=disabled\nRestart=on-failure\nActiveState=inactive\n");
        check(l.ok() && l.config().restoreCommands().equals(List.of(List.of("systemctl", "unmask", "u.service"),
                List.of("systemctl", "disable", "u.service"))), "service config: a disabled unit is restored disabled, not enabled");
        check(!ServiceConfig.parseSystemd("u.service", "Restart=no\n").ok(), "service config: missing UnitFileState refuses");

        // A fake service manager: freeze changes state; restore puts back whatever the commands say.
        Path dir = Files.createTempDirectory("gateb-selfcheck-freeze");
        java.util.Map<String, String> unit = new java.util.HashMap<>(java.util.Map.of("UnitFileState", "disabled"));
        boolean[] sabotage = {false};
        ServiceFreeze.Shell shell = (allowFailure, cmd) -> {
            if (cmd.get(0).equals("systemctl") && cmd.get(1).equals("show")) {
                return "UnitFileState=" + unit.get("UnitFileState") + "\nRestart=on-failure\nActiveState=inactive\n";
            }
            switch (cmd.get(1)) {
                case "mask" -> unit.put("UnitFileState", "masked");
                case "unmask" -> unit.put("UnitFileState", "disabled");
                case "enable" -> unit.put("UnitFileState", sabotage[0] ? "disabled" : "enabled");
                case "disable" -> unit.put("UnitFileState", sabotage[0] ? "enabled" : "disabled");
                default -> { }
            }
            return "";
        };
        ServiceFreeze f = new ServiceFreeze(ServiceConfig.Platform.SYSTEMD, shell, dir);
        f.freeze(List.of("u.service"));
        check(unit.get("UnitFileState").equals("masked") && f.recorded().isPresent(), "service freeze: frozen with a durable snapshot");
        f.freeze(List.of("u.service"));
        check(f.recorded().get().get(0).values().get("UnitFileState").equals("disabled"),
                "service freeze: a repeated M-2 keeps the original snapshot, never the frozen state");
        f.unfreeze(List.of("u.service"));
        check(unit.get("UnitFileState").equals("disabled") && f.recorded().isEmpty(),
                "service freeze: restored to the recorded 'disabled' and verified");
        boolean noSnapshotRefused = false;
        try {
            f.unfreeze(List.of("u.service"));
        } catch (ServiceFreeze.RestorationFailedException e) {
            noSnapshotRefused = true;
        }
        check(noSnapshotRefused, "service freeze: restoration without a recorded snapshot fails visibly");
        f.freeze(List.of("u.service"));
        sabotage[0] = true;
        boolean mismatchRefused = false;
        try {
            f.unfreeze(List.of("u.service"));
        } catch (ServiceFreeze.RestorationFailedException e) {
            mismatchRefused = true;
        }
        check(mismatchRefused && f.recorded().isPresent(), "service freeze: a restored state that differs fails visibly and keeps the snapshot");
    }

    /** V-H evaluator decisions on synthetic observations (plan §5.5). */
    static void vhEvaluator() {
        var a = new gateb.identity.VhEvaluator.Observation("cell", "svc", true, "v1", "src");
        var b = new gateb.identity.VhEvaluator.Observation("cell", "admin", true, "v1", "src");
        var c = new gateb.identity.VhEvaluator.Observation("cell", "other", true, "v2", "src");
        var r = new gateb.identity.VhEvaluator.Observation("cell", "denied", false, null, "unreadable");
        check(gateb.identity.VhEvaluator.accounts(List.of(a, b)).outcome().equals("PASS"), "V-H: equal values across accounts pass");
        check(gateb.identity.VhEvaluator.accounts(List.of(a, c)).outcome().equals("FAIL"), "V-H: a different value fails");
        check(gateb.identity.VhEvaluator.accounts(List.of(a, r)).outcome().equals("FAIL"), "V-H: an account that cannot read fails point 1");
        var boot = new gateb.identity.VhEvaluator.Observation("after-reboot", "svc", true, "v1", "src");
        var bootChanged = new gateb.identity.VhEvaluator.Observation("after-reboot", "svc", true, "v2", "src");
        var init = new gateb.identity.VhEvaluator.Observation("initial", "svc", true, "v1", "src");
        check(gateb.identity.VhEvaluator.stability(List.of(init, boot), List.of("initial", "after-reboot")).outcome().equals("PASS"),
                "V-H: stable across a routine event passes");
        check(gateb.identity.VhEvaluator.stability(List.of(init, bootChanged), List.of("initial", "after-reboot")).outcome().equals("FAIL"),
                "V-H: a change after a routine event fails");
        check(gateb.identity.VhEvaluator.stability(List.of(init), List.of("initial", "after-reboot")).outcome().equals("INVALID"),
                "V-H: a missing event observation is INVALID");
    }

    /** F-O evaluator decisions on synthetic timelines. */
    static void foAnalyzer() {
        String a = "00000000-0000-0000-0000-00000000000a";
        String b = "00000000-0000-0000-0000-00000000000b";
        String hi = "f0000000-0000-0000-0000-000000000001"; // sorts after a and b unsigned; before them signed
        String pre = "SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [";
        List<String> good = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]", "3\tt\t1\tEXEC\t" + pre + hi + ", i2]",
                "4\tt\t1\tEXEC\tUPDATE gas.file_operation SET state = ? WHERE operation_id = ? || [PROMOTING, " + a + "]",
                "5\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(good).outcome().equals("PASS"), "F-O: prefix first, ascending unsigned uuid order -> PASS");
        List<String> late = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\tSELECT 1 FROM gas.file_content WHERE content_id = ? FOR SHARE || [x]",
                "3\tt\t1\tEXEC\t" + pre + a + ", i1]", "4\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(late).outcome().equals("FAIL"), "F-O: a lock before the prefix -> FAIL");
        List<String> setting = List.of("1	t	1	BEGIN	", "2	t	1	EXEC	SELECT set_config('lock_timeout', ?, true) || [3000ms]",
                "3	t	1	EXEC	" + pre + a + ", i1]", "4	t	1	EXEC	" + pre + hi + ", i2]", "5	t	1	COMMIT	");
        check(gateb.fo.FoAnalyzer.evaluate(setting).outcome().equals("PASS"), "F-O: a leading lock_timeout setting, then the prefix -> PASS");
        List<String> again = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]", "3\tt\t1\tEXEC\t" + pre + a + ", i1]",
                "4\tt\t1\tEXEC\t" + pre + hi + ", i2]", "5\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(again).outcome().equals("PASS"), "F-O: the same row locked twice in the prefix (no new lock) -> PASS");
        List<String> againDesc = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + hi + ", i1]", "3\tt\t1\tEXEC\t" + pre + hi + ", i1]",
                "4\tt\t1\tEXEC\t" + pre + b + ", i2]", "5\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(againDesc).outcome().equals("FAIL"), "F-O: a repeated row then a lower one -> FAIL");
        List<String> settingThenLock = List.of("1	t	1	BEGIN	", "2	t	1	EXEC	SELECT set_config('lock_timeout', ?, true) || [3000ms]",
                "3	t	1	EXEC	SELECT 1 FROM gas.file_content WHERE content_id = ? FOR SHARE || [x]",
                "4	t	1	EXEC	" + pre + a + ", i1]", "5	t	1	COMMIT	");
        check(gateb.fo.FoAnalyzer.evaluate(settingThenLock).outcome().equals("FAIL"), "F-O: setting, then a lock before the prefix -> FAIL");
        List<String> desc = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + hi + ", i1]", "3\tt\t1\tEXEC\t" + pre + b + ", i2]",
                "4\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(desc).outcome().equals("FAIL"), "F-O: descending (signed-order) prefix -> FAIL");
        List<String> bare = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]", "3\tt\t1\tCOMMIT\t",
                "4\tt\t2\tBEGIN\t", "5\tt\t2\tEXEC\tUPDATE gas.file_operation SET state = ? WHERE operation_id = ? || [BLOCKED, " + b + "]",
                "6\tt\t2\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(bare).outcome().equals("INCONCLUSIVE"), "F-O: unprefixed unclassified O write -> INCONCLUSIVE");
        check(gateb.fo.FoAnalyzer.evaluate(List.of()).outcome().equals("INVALID"), "F-O: no EDT observed -> INVALID");
        List<String> castPredicate = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]", "3\tt\t1\tCOMMIT\t",
                "4\tt\t2\tBEGIN\t", "5\tt\t2\tEXEC\tUPDATE gas.file_operation SET state = ? WHERE operation_id = ? AND state = ? AND effect_interval_id = CAST(? AS uuid) || [PROMOTED, " + a + ", PROMOTING, i1]",
                "6\tt\t2\tCOMMIT\t", "7\tt\t3\tEXEC\tUPDATE gas.file_operation SET attempts = attempts + 1, updated_at = clock_timestamp() WHERE operation_id = ? || [" + a + "]");
        var cp = gateb.fo.FoAnalyzer.evaluate(castPredicate);
        check(cp.outcome().equals("PASS") && cp.classes().keySet().stream().anyMatch(k -> k.contains("Gate C")),
                "F-O: CAST-form interval predicate recognised; autocommit bookkeeping named for the Gate C inventory");
        List<String> reassert = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]",
                "3\tt\t1\tEXEC\tUPDATE gas.file_operation SET state = ? WHERE operation_id = ? || [BLOCKED, " + a + "]",
                "4\tt\t1\tEXEC\t" + pre + a + ", i1]", "5\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(reassert).outcome().equals("PASS"), "F-O: re-asserting an operation already in the prefix is no new lock");
        List<String> appended = List.of("1\tt\t1\tBEGIN\t", "2\tt\t1\tEXEC\t" + pre + a + ", i1]",
                "3\tt\t1\tEXEC\tUPDATE gas.file_operation SET state = ? WHERE operation_id = ? || [BLOCKED, " + a + "]",
                "4\tt\t1\tEXEC\t" + pre + hi + ", i2]", "5\tt\t1\tCOMMIT\t");
        check(gateb.fo.FoAnalyzer.evaluate(appended).outcome().equals("FAIL"), "F-O: a new operation locked after other statements -> FAIL");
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

    /** A synthetic host for the CW-1 candidate (D4-39): every observation outcome without touching processes. */
    record FakeHost(boolean windows, String ns, String hiding, String stat, Class<? extends java.io.IOException> statError,
                    boolean entryExists, Optional<Optional<Instant>> open, Boolean javaListed, Boolean tasklistListed)
            implements gateb.identity.OsProcessIdentity.Host {
        @Override
        public Optional<String> ownPidNamespace() {
            return Optional.ofNullable(ns);
        }

        @Override
        public Optional<String> procHiding() {
            return Optional.ofNullable(hiding);
        }

        @Override
        public String readStat(long pid) throws java.io.IOException {
            if (statError == java.nio.file.NoSuchFileException.class) {
                throw new java.nio.file.NoSuchFileException("/proc/" + pid + "/stat");
            }
            if (statError == java.nio.file.AccessDeniedException.class) {
                throw new java.nio.file.AccessDeniedException("/proc/" + pid + "/stat");
            }
            if (statError != null) {
                throw new java.io.IOException("No such process");
            }
            return stat;
        }

        @Override
        public boolean procEntryExists(long pid) {
            return entryExists;
        }

        @Override
        public Optional<Optional<Instant>> javaOpen(long pid) {
            return open;
        }

        @Override
        public Optional<Boolean> listedByJava(long pid) {
            return Optional.ofNullable(javaListed);
        }

        @Override
        public Optional<Boolean> listedByTasklist(long pid) {
            return Optional.ofNullable(tasklistListed);
        }
    }

    static FakeHost linux(String stat, Class<? extends java.io.IOException> err, boolean exists, String hiding, String ns) {
        return new FakeHost(false, ns, hiding, stat, err, exists, Optional.empty(), null, null);
    }

    static void candidateIdentity() {
        String init = gateb.identity.OsProcessIdentity.INITIAL_PID_NAMESPACE;
        String stat = "4242 (java (gas) x) S 1 4242 4242 0 -1 4194560 100 0 0 0 5 6 0 0 20 0 30 0 987654 123456 789 18446744073709551615";
        Instant ticks = Instant.EPOCH.plus(987654, java.time.temporal.ChronoUnit.MICROS);
        var cls = (java.util.function.BiFunction<gateb.identity.OsProcessIdentity.Host, Instant, Classification>)
                (h, rec) -> gateb.identity.OsProcessIdentity.classify(h, 4242, rec).classification();
        // Linux
        check(cls.apply(linux(stat, null, true, null, init), ticks) == Classification.SAME, "cand linux same ticks (command with spaces and ')')");
        check(cls.apply(linux(stat, null, true, null, init), ticks.plusNanos(1000)) == Classification.DIFFERENT, "cand linux other ticks");
        check(cls.apply(linux(null, java.nio.file.NoSuchFileException.class, false, null, init), ticks) == Classification.ABSENT,
                "cand linux no procfs entry, no hiding -> ABSENT");
        check(cls.apply(linux(null, java.nio.file.NoSuchFileException.class, false, "hidepid=2", init), ticks) == Classification.REFUSE,
                "cand linux no entry under hidepid -> REFUSE");
        check(cls.apply(linux(null, java.nio.file.AccessDeniedException.class, true, null, init), ticks) == Classification.REFUSE,
                "cand linux access denied -> REFUSE");
        check(cls.apply(linux(null, java.io.IOException.class, false, null, init), ticks) == Classification.ABSENT,
                "cand linux ended during read (entry gone) -> ABSENT");
        check(cls.apply(linux(null, java.io.IOException.class, true, null, init), ticks) == Classification.REFUSE,
                "cand linux read error, entry present -> REFUSE");
        check(cls.apply(linux(stat, null, true, null, "pid:[4026532999]"), ticks) == Classification.REFUSE,
                "cand linux non-initial PID namespace -> REFUSE");
        check(cls.apply(linux(stat, null, true, null, null), ticks) == Classification.REFUSE, "cand linux namespace unreadable -> REFUSE");
        check(cls.apply(linux("4242 (java) S 1 2", null, true, null, init), ticks) == Classification.REFUSE, "cand linux truncated stat -> REFUSE");
        check(cls.apply(linux("4243 (java) S 1 4242 4242 0 -1 4194560 100 0 0 0 5 6 0 0 20 0 30 0 987654 1", null, true, null, init), ticks)
                == Classification.REFUSE, "cand linux stat of another pid -> REFUSE");
        check(cls.apply(linux(stat.replace(" 987654 ", " 98x654 "), null, true, null, init), ticks) == Classification.REFUSE,
                "cand linux non-numeric starttime -> REFUSE");
        check(cls.apply(linux(stat, null, true, null, init), Instant.parse("2026-11-26T12:00:00.1234561Z")) == Classification.REFUSE,
                "cand refuses non-canonical record");
        // Windows
        Instant win = Instant.parse("2026-12-04T10:00:00.1234567Z");
        Instant winC = Instant.parse("2026-12-04T10:00:00.123456Z");
        var openOk = new FakeHost(true, null, null, null, null, true, Optional.of(Optional.of(win)), true, true);
        check(cls.apply(openOk, winC) == Classification.SAME, "cand windows opened, same creation");
        check(cls.apply(openOk, winC.minusNanos(1000)) == Classification.DIFFERENT, "cand windows opened, other creation");
        var openNoTime = new FakeHost(true, null, null, null, null, true, Optional.of(Optional.empty()), true, true);
        check(cls.apply(openNoTime, winC) == Classification.REFUSE, "cand windows opened without creation time -> REFUSE");
        var denied = new FakeHost(true, null, null, null, null, true, Optional.empty(), true, true);
        check(cls.apply(denied, winC) == Classification.REFUSE, "cand windows listed but not openable -> REFUSE (not ABSENT)");
        var deniedJavaOnly = new FakeHost(true, null, null, null, null, true, Optional.empty(), true, false);
        check(cls.apply(deniedJavaOnly, winC) == Classification.REFUSE, "cand windows listed by one witness -> REFUSE");
        var deniedTaskOnly = new FakeHost(true, null, null, null, null, true, Optional.empty(), false, true);
        check(cls.apply(deniedTaskOnly, winC) == Classification.REFUSE, "cand windows listed by tasklist only -> REFUSE");
        var gone = new FakeHost(true, null, null, null, null, false, Optional.empty(), false, false);
        check(cls.apply(gone, winC) == Classification.ABSENT, "cand windows in neither list -> ABSENT");
        var noList = new FakeHost(true, null, null, null, null, false, Optional.empty(), false, null);
        check(cls.apply(noList, winC) == Classification.REFUSE, "cand windows list unavailable -> REFUSE");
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

    static final long T0 = 1000 * S;
    /** Schedule origin three cycles before t0, so the warm-up at t0 - 1 s gives t0 by the selection rule. */
    static final long ORIGIN = T0 - 3 * I;

    /** Builds a synthetic run: a warm-up renewal at t0 - 1 s, then renewals at the given offsets (ns from t0). */
    static Run synth(int ops, int intervals, long[] offsetsPerRenewal, long commitLag, long readbackLag,
                     long readbackDuration, long xidAdvance) {
        List<UUID> opIds = new ArrayList<>();
        for (int i = 0; i < ops; i++) {
            opIds.add(new UUID(0x1000L, i + 1));
        }
        List<Renewal> rs = new ArrayList<>();
        List<Readback> rb = new ArrayList<>();
        long seq = 0;
        long xid = 1000;
        long xmin = 500;
        Instant base = Instant.parse("2026-11-26T00:00:00Z");
        XidSample initial = new XidSample(999, T0 - 30 * S, T0 - 30 * S + 1000);
        for (int o = 0; o < ops; o++) {
            List<Long> offs = new ArrayList<>();
            offs.add(-S); // warm-up, identified before t0
            for (long off : offsetsPerRenewal) {
                offs.add(off);
            }
            for (long off : offs) {
                long begin = T0 + off + o * 1_000_000L;
                long cs = begin + commitLag;
                long cr = cs + 500_000L;
                Instant alive = base.plusNanos((++seq) * 1000);
                Renewal w = new Renewal(seq, opIds.get(o), alive, ++xmin, ++xid, 1, 77, "bs", 0, begin, cs, cr,
                        CommitOutcome.COMMITTED);
                rs.add(w);
                long send = cr + readbackLag;
                rb.add(new Readback(seq + 1_000_000, opIds.get(o), send, send + readbackDuration, true, opIds.get(o),
                        alive, xmin, "RECEIVING", 78));
            }
        }
        long last = rb.stream().mapToLong(Readback::completeReceiptNs).max().orElse(T0);
        XidSample fin = new XidSample(999 + xidAdvance, last + S, last + S + 1000);
        return new Run("synthetic", false, ops, opIds, ORIGIN, I, T0, I, intervals, initial, fin, true, true, rs, rb,
                List.of());
    }

    static Run with(Run r, List<Renewal> renewals, List<Readback> readbacks, long t0, List<String> defects) {
        return new Run(r.runId(), r.acceptanceRun(), r.operationCount(), r.operations(), r.scheduleOriginNs(),
                r.schedulePeriodNs(), t0, r.intervalNs(), r.intervals(), r.initialSample(), r.finalSample(),
                r.trackCommitTimestamp(), r.allTimesFromOneJvm(), renewals, readbacks, defects);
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

        // GAS-GB-PREP-002/003 (D4-38 continuation): incomplete evidence never yields PASS. One readback is removed: the
        // renewal it identified has no credit, so the result is not PASS (INCONCLUSIVE).
        Run full = synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        List<Readback> missingOne = new ArrayList<>(full.readbacks());
        missingOne.remove(30);
        var incomplete = FrEvaluator.evaluate(with(full, full.renewals(), missingOne, full.t0Ns(), List.of()));
        check(incomplete.outcome() != Outcome.PASS, "F-R one missing readback -> not PASS (" + incomplete.summary() + ")");
        // Delayed scheduling: one cycle starts after its interval's deadline (a skipped interval): never PASS.
        long[] delayed = fixedRate(60, 100_000_000L);
        delayed[20] = delayed[20] + I;
        var skipped = FrEvaluator.evaluate(synth(3, 60, delayed, 2_000_000L, 1_000_000L, 2_000_000L, 5000));
        check(skipped.outcome() != Outcome.PASS, "F-R delayed cycle skipping an interval -> not PASS (" + skipped.summary() + ")");

        // xid advance not below 2^31: INVALID.
        var wrap = FrEvaluator.evaluate(synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L,
                1L << 31));
        check(wrap.outcome() == Outcome.INVALID, "F-R xid no-reuse violated -> INVALID");

        // Fewer than 60 intervals: INVALID.
        var short59 = FrEvaluator.evaluate(synth(3, 59, fixedRate(59, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000));
        check(short59.outcome() == Outcome.INVALID, "F-R 59 intervals -> INVALID");

        // Acceptance-run flag with 3 operations: INVALID (Q-A requires 100).
        Run r = synth(3, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        Run acc = new Run(r.runId(), true, r.operationCount(), r.operations(), r.scheduleOriginNs(), I, r.t0Ns(),
                r.intervalNs(), r.intervals(), r.initialSample(), r.finalSample(), true, true, r.renewals(),
                r.readbacks(), List.of());
        check(FrEvaluator.evaluate(acc).outcome() == Outcome.INVALID, "F-R acceptance run with 3 ops -> INVALID");

        // A readback matching values but sent before the renewal's COMMIT returned does not identify it.
        Run base = synth(1, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        List<Readback> early = new ArrayList<>();
        for (Readback b : base.readbacks()) {
            Renewal w = base.renewals().stream().filter(x -> x.aliveAt().equals(b.returnedAliveAt())).findFirst().orElseThrow();
            long send = w.commitReturnNs() - 1;
            early.add(new Readback(b.seq(), b.operationId(), send, send + 2_000_000L, true, b.returnedOperationId(),
                    b.returnedAliveAt(), b.returnedXmin(), "RECEIVING", b.backendPid()));
        }
        check(FrEvaluator.evaluate(with(base, base.renewals(), early, T0, List.of())).outcome() != Outcome.PASS,
                "F-R readback before COMMIT return never credits");

        // A harness defect makes the run INVALID.
        check(FrEvaluator.evaluate(with(r, r.renewals(), r.readbacks(), T0, List.of("operation left RECEIVING")))
                .outcome() == Outcome.INVALID, "F-R harness defect -> INVALID");

        frT0Rule();
        frWarmUpAndSoundness();
    }

    /** GAS-GB-PREP-002: the t0 selection rule and its enforcement. */
    static void frT0Rule() {
        check(FrT0Rule.t0(100, 10, 100) == 100, "t0 rule: precondition at a cycle start -> that start");
        check(FrT0Rule.t0(100, 10, 101) == 110, "t0 rule: precondition inside a cycle -> next start");
        check(FrT0Rule.t0(100, 10, 50) == 100, "t0 rule: precondition before origin -> origin");
        Run r = synth(2, 60, fixedRate(60, 100_000_000L), 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        check(FrEvaluator.evaluate(r).outcome() == Outcome.PASS, "t0 rule: synthetic t0 follows the rule");
        // A t0 shifted by one period (cherry-picked) is INVALID, even though every interval might be credited.
        var shifted = FrEvaluator.evaluate(with(r, r.renewals(), r.readbacks(), T0 + I, List.of()));
        check(shifted.outcome() == Outcome.INVALID
                && shifted.invalidReasons().stream().anyMatch(s -> s.startsWith("t0 does not follow")),
                "t0 rule: recorded t0 differing from the rule -> INVALID");
        // An unaligned t0 (half a period off) is equally INVALID.
        check(FrEvaluator.evaluate(with(r, r.renewals(), r.readbacks(), T0 - I / 2, List.of())).outcome()
                == Outcome.INVALID, "t0 rule: unaligned t0 -> INVALID");
    }

    /** GAS-GB-PREP-003: the warm-up reading and the three conditions that keep it from producing an incorrect FAIL. */
    static void frWarmUpAndSoundness() {
        // Miss in interval 0: the only renewal before the deadline is the warm-up (visible by t0); the next is
        // sent after the deadline. A demonstrated miss -> FAIL.
        long[] skip0 = new long[60];
        for (int k = 0; k < 60; k++) {
            skip0[k] = (k + 1) * I + 100_000_000L;      // interval 0 gets none; later intervals one each
        }
        Run miss0 = synth(1, 60, skip0, 2_000_000L, 1_000_000L, 2_000_000L, 5000);
        var v0 = FrEvaluator.evaluate(miss0);
        check(v0.outcome() == Outcome.FAIL && v0.gaps().size() == 1 && v0.gaps().get(0).interval() == 0,
                "warm-up: miss in interval 0 is demonstrated -> FAIL (" + v0.summary() + ")");

        // Condition 1: if the warm-up renewal is NOT eligible (xid8 <= initial sample) it cannot support the
        // demonstration; the precondition then fails too -> INVALID, never FAIL.
        List<Renewal> ineligible = new ArrayList<>();
        for (Renewal w : miss0.renewals()) {
            ineligible.add(w.beginSendNs() < T0 ? new Renewal(w.seq(), w.operationId(), w.aliveAt(), w.writerXmin(), 999,
                    w.rowCount(), w.backendPid(), w.backendStart(), w.cycle(), w.beginSendNs(), w.commitSendNs(),
                    w.commitReturnNs(), w.outcome()) : w);
        }
        check(FrEvaluator.evaluate(with(miss0, ineligible, miss0.readbacks(), T0, List.of())).outcome() != Outcome.FAIL,
                "warm-up condition 1: ineligible warm-up never yields FAIL");

        // Condition 2: an unlogged writer of the row (a version no logged renewal produced) -> INVALID, never FAIL.
        List<Readback> foreign = new ArrayList<>(miss0.readbacks());
        long send = T0 + I / 2;
        foreign.add(new Readback(9_999_999, miss0.operations().get(0), send, send + 1_000_000L, true,
                miss0.operations().get(0), Instant.parse("2027-01-01T00:00:00Z"), 123456789L, "RECEIVING", 78));
        var vf = FrEvaluator.evaluate(with(miss0, miss0.renewals(), foreign, T0, List.of()));
        check(vf.outcome() == Outcome.INVALID
                && vf.invalidReasons().stream().anyMatch(s -> s.contains("renewal log incomplete")),
                "warm-up condition 2: unlogged row version -> INVALID");

        // Condition 3: a renewal of UNKNOWN outcome whose COMMIT was sent before the deadline blocks the
        // demonstration -> INCONCLUSIVE; recorded as NOT_COMMITTED with no COMMIT sent it would not.
        List<Renewal> withUnknown = new ArrayList<>(miss0.renewals());
        UUID op = miss0.operations().get(0);
        withUnknown.add(new Renewal(777_777, op, null, -1, 5_000_000, 0, 77, "bs", 0, T0 + 100_000_000L,
                T0 + 102_000_000L, null, CommitOutcome.UNKNOWN));
        check(FrEvaluator.evaluate(with(miss0, withUnknown, miss0.readbacks(), T0, List.of())).outcome()
                == Outcome.INCONCLUSIVE, "warm-up condition 3: UNKNOWN COMMIT before the deadline -> INCONCLUSIVE");
        List<Renewal> withAborted = new ArrayList<>(miss0.renewals());
        withAborted.add(new Renewal(777_778, op, null, -1, 5_000_001, 0, 77, "bs", 0, T0 + 100_000_000L,
                null, null, CommitOutcome.NOT_COMMITTED));
        check(FrEvaluator.evaluate(with(miss0, withAborted, miss0.readbacks(), T0, List.of())).outcome()
                == Outcome.FAIL, "aborted before COMMIT (NOT_COMMITTED) does not block a demonstrated miss");

        // An operation observed outside RECEIVING -> INVALID.
        List<Readback> left = new ArrayList<>(miss0.readbacks());
        Readback b = left.get(left.size() - 1);
        left.set(left.size() - 1, new Readback(b.seq(), b.operationId(), b.sendNs(), b.completeReceiptNs(), true,
                b.returnedOperationId(), b.returnedAliveAt(), b.returnedXmin(), "ABANDONED", b.backendPid()));
        check(FrEvaluator.evaluate(with(miss0, miss0.renewals(), left, T0, List.of())).outcome() == Outcome.INVALID,
                "operation leaving RECEIVING -> INVALID");
    }

    /**
     * GAS-GB-PREP-004 component check of the identity PRIMITIVE only (temporary files; no lock is taken, no protected
     * directory, no service account). It is not P2 evidence: P2 test point 7 runs under the plan's conditions.
     */
    static void fenceIdentity() throws Exception {
        Path dir = Files.createTempDirectory("gateb-identity").toRealPath();
        Path fence = dir.resolve("installation.fence");
        Path anchor = FileIdentity.anchorFor(fence);
        FileIdentity.provision(fence);
        check(FileIdentity.checkSameObject(fence, anchor).isEmpty(), "identity: provisioned object accepted");
        boolean refusedReprovision = false;
        try {
            FileIdentity.provision(fence);
        } catch (java.nio.file.FileAlreadyExistsException e) {
            refusedReprovision = true;
        }
        check(refusedReprovision, "identity: provisioning refuses an existing object");
        Files.delete(fence);
        check(FileIdentity.checkSameObject(fence, anchor).isPresent(), "identity: missing object refused");
        Files.writeString(fence, "re-created");
        check(FileIdentity.checkSameObject(fence, anchor).isPresent(), "identity: re-created object refused");
        Path other = dir.resolve("other");
        Files.writeString(other, "x");
        Files.move(other, fence, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        check(FileIdentity.checkSameObject(fence, anchor).isPresent(), "identity: replaced object refused");
        Files.delete(anchor);
        check(FileIdentity.checkSameObject(fence, anchor).isPresent(), "identity: missing anchor refused");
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
