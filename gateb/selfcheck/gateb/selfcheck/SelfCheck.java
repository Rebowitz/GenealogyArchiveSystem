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
        eligibility();
        persistentGuard();
        cp04Authority();
        Cp02Controls.run();
        Cp45Controls.run();
        serviceFreeze();
        vhEvaluator();
        foAnalyzer();
        startInstants();
        classifier();
        adoptedIdentity();
        machineId();
        procStat();
        acceptedInterval();
        frEvaluator();
        evidence();
        fenceIdentity();
        approvedExecutables();
        migrationAdmission();
        repairSettlementChecks();
        HelperLifecycleCheck.run(SelfCheck::check);
        ReleaseControls.run(); // D4-46 Assignment 44: K-1 to K-14 local controls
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

    /** D4-40 FP-03 (GB-IR-02): the managed-transaction admission scan on synthetic bypass attempts and the real chains. */
    static void migrationAdmission() throws Exception {
        java.util.function.Function<String, Boolean> refused = sql -> !gateb.db.MigrationScriptScanner.problems(sql).isEmpty();
        check(!refused.apply("CREATE TABLE gas.t (id int);\nINSERT INTO gas.t VALUES (1);"), "admission: ordinary DDL/DML admitted");
        check(!refused.apply("DO $$ BEGIN PERFORM 1; END $$;"), "admission: DO body with BEGIN/END admitted (runs inside the block)");
        check(!refused.apply("CREATE FUNCTION gas.f() RETURNS int LANGUAGE plpgsql AS $fn$ BEGIN RETURN 1; END; $fn$;"), "admission: function body admitted");
        check(!refused.apply("INSERT INTO gas.t(s) VALUES ('COMMIT; BEGIN');"), "admission: keywords in a string admitted");
        check(!refused.apply("-- commit\nSELECT 1; /* ROLLBACK */"), "admission: keywords in comments admitted");
        check(!refused.apply("CREATE TABLE \"commit\" (id int);"), "admission: quoted identifier admitted");
        check(!refused.apply("SELECT $1abc;"), "admission: a positional-parameter-like token is not a dollar quote");
        for (String bad : new String[] {"COMMIT;", "commit;", "  Commit\n ;", "INSERT INTO t VALUES (1);\nCOMMIT;\nINSERT INTO t VALUES (2);",
                "END;", "END TRANSACTION;", "BEGIN;", "START TRANSACTION;", "ROLLBACK;", "ABORT;", "SAVEPOINT a;", "RELEASE SAVEPOINT a;",
                "ROLLBACK TO SAVEPOINT a;", "PREPARE TRANSACTION 'x';", "COMMIT PREPARED 'x';", "SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;",
                "SET SESSION CHARACTERISTICS AS TRANSACTION READ ONLY;", "CALL gas.p();", "VACUUM gas.t;",
                "CREATE INDEX CONCURRENTLY i ON gas.t(id);", "create\n index\n concurrently i on gas.t(id);", "DROP INDEX CONCURRENTLY i;",
                "CREATE DATABASE x;", "ALTER SYSTEM SET work_mem = '1MB';", "/* x */ COMMIT /* y */;", "-- c\nCOMMIT",
                "SELECT 1;\n-- flyway:executeInTransaction=false\n", "/* flyway : mixed=true */ SELECT 1;", "\\set ON_ERROR_STOP on\nSELECT 1;",
                "SELECT 'unterminated;", "SELECT $$ unterminated;", "/* unterminated", "SELECT \"unterminated;",
                "SELECT E'it\\'s'; COMMIT;", "SELECT /* nested /* */ still */ 1; COMMIT;"}) {
            check(refused.apply(bad), "admission: refused " + bad.replace('\n', '|'));
        }
        // The real chains (when this self-check runs inside the repository): production V0001..., gateb test-only chains.
        Path root = Path.of("..").toAbsolutePath().normalize();
        List<Path> dirs = List.of(root.resolve("src/main/resources/db/migration"), root.resolve("gateb/sql/migration"),
                root.resolve("gateb/sql/migration-proof1e"), root.resolve("gateb/sql/migration-cw2-nontx"));
        if (!Files.isDirectory(dirs.get(0))) {
            return;
        }
        int admitted = 0;
        for (Path d : dirs) {
            try (var st = Files.list(d)) {
                for (Path f : st.sorted().toList()) {
                    List<String> pr = gateb.db.MigrationScriptScanner.problems(Files.readString(f));
                    boolean nonTx = d.getFileName().toString().equals("migration-cw2-nontx");
                    check(nonTx != pr.isEmpty(), "admission: real script " + d.getFileName() + "/" + f.getFileName()
                            + (nonTx ? " refused" : " admitted") + (pr.isEmpty() ? "" : " " + pr));
                    admitted += pr.isEmpty() ? 1 : 0;
                }
            }
        }
        check(admitted > 25, "admission: the real chains were scanned (" + admitted + " admitted)");
        corpus(root);
    }

    /** D4-41 CP-02: the authenticated corpus, exact root binding, placeholder contexts and lexical-setting refusals. */
    static void corpus(Path root) throws Exception {
        var mc = gateb.db.MigrationCorpus.load(root.resolve(gateb.db.MigrationCorpus.MANIFEST),
                gateb.db.MigrationCorpus.APPROVED_MANIFEST_SHA256);
        check(mc.problem() == null, "corpus: the reviewed manifest authenticates (" + mc.problem() + ")");
        check(gateb.db.MigrationCorpus.load(root.resolve(gateb.db.MigrationCorpus.MANIFEST), "0".repeat(64)).problem() != null,
                "corpus: a manifest with another digest is refused");
        check(gateb.db.MigrationCorpus.locateRepositoryRoot(root.resolve("gateb/src")) != null, "corpus: repository root located");
        for (String id : List.of("gateb/sql/migration", "gateb/sql/migration-proof1e", "gateb/sql/migration-cw2-nontx")) {
            String[] out = new String[1];
            List<String> pr = gateb.db.MigrationCorpus.checkDirectory(mc, root, root.resolve(id), out);
            check(pr.isEmpty() && id.equals(out[0]), "corpus: approved root " + id + " matches exactly " + pr);
        }
        var cp = mc.byRoot().get(gateb.db.MigrationCorpus.CLASSPATH_ROOT);
        try (var st = Files.list(root.resolve("src/main/resources/db/migration"))) {
            List<Path> files = st.sorted().toList();
            boolean all = files.size() == cp.size();
            for (Path f : files) {
                var en = cp.get(f.getFileName().toString());
                all &= en != null && en.sha256().equals(gateb.db.MigrationCorpus.sha256(Files.readAllBytes(f)));
            }
            check(all, "corpus: the authentic chain (" + files.size() + " scripts) is exactly the approved classpath corpus");
        }
        // scratch roots: a copy at another real path, extra, modified, missing and linked files
        Path tmp = Files.createTempDirectory("gateb-corpus");
        try {
            Path copy = Files.createDirectories(tmp.resolve("gateb/sql/migration-proof1e"));
            try (var st = Files.list(root.resolve("gateb/sql/migration-proof1e"))) {
                for (Path f : st.toList()) {
                    Files.copy(f, copy.resolve(f.getFileName().toString()));
                }
            }
            String[] out = new String[1];
            check(gateb.db.MigrationCorpus.checkDirectory(mc, root, copy, out).stream().anyMatch(x -> x.contains("not an approved migration root")),
                    "corpus: identical bytes at an unapproved real path are refused");
            check(gateb.db.MigrationCorpus.checkDirectory(mc, tmp, copy, out).isEmpty(), "corpus: the copy matches when ITS root is the approved root (synthetic)");
            Files.writeString(copy.resolve("V9099__gateb_test_only_extra.sql"), "SELECT 1;\n");
            check(gateb.db.MigrationCorpus.checkDirectory(mc, tmp, copy, out).stream().anyMatch(x -> x.contains("unapproved file")),
                    "corpus: an extra file is refused");
            Files.delete(copy.resolve("V9099__gateb_test_only_extra.sql"));
            Path step1 = copy.resolve("V9003__gateb_test_only_proof1e_step1.sql");
            byte[] orig = Files.readAllBytes(step1);
            Files.writeString(step1, Files.readString(step1) + "\n-- changed\n");
            check(gateb.db.MigrationCorpus.checkDirectory(mc, tmp, copy, out).stream().anyMatch(x -> x.contains("modified script")),
                    "corpus: a modified script is refused");
            Files.delete(step1);
            check(gateb.db.MigrationCorpus.checkDirectory(mc, tmp, copy, out).stream().anyMatch(x -> x.contains("missing")),
                    "corpus: a missing approved script is refused");
            Files.write(step1, orig);
            check(gateb.db.MigrationCorpus.checkDirectory(mc, tmp, copy, out).isEmpty(), "corpus: restored copy matches again");
        } finally {
            try (var w = Files.walk(tmp)) {
                for (Path x : w.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(x);
                }
            }
        }
        String sha = "a".repeat(64);
        for (String bad : new String[] {"x\tV1__a.sql\t" + sha + "\tAPPROVED", "gateb/sql/migration\tR__a.sql\t" + sha + "\tAPPROVED",
                "gateb/sql/migration\tV1__a.sql\tshort\tAPPROVED", "gateb/sql/migration\tV1__a.sql\t" + sha + "\tMAYBE",
                "gateb/sql/migration\tV1__a.sql\t" + sha + "\tAPPROVED\ngateb/sql/migration\tV1__a.sql\t" + sha + "\tAPPROVED",
                "gateb/sql/migration\tV1__a.sql\t" + sha + "\tAPPROVED\ngateb/sql/migration-x\tV1__b.sql\t" + sha + "\tAPPROVED", ""}) {
            check(gateb.db.MigrationCorpus.parse(bad).problem() != null, "corpus: malformed or ambiguous manifest refused: " + bad.replace('\n', '|'));
        }
        // placeholder contexts
        String v9002 = Files.readString(root.resolve("gateb/sql/migration/V9002__gateb_test_only_installation_state_and_receipts.sql"));
        var phs = gateb.db.MigrationScriptScanner.placeholders(v9002);
        check(!phs.isEmpty() && phs.stream().allMatch(x -> x.context().equals(gateb.db.MigrationScriptScanner.STRING)),
                "placeholders: every V9002 placeholder is in a standard string literal (" + phs.size() + ")");
        String[][] ctx = {{"SELECT ${a};", "code"}, {"-- ${a}\nSELECT 1;", "line comment"}, {"/* ${a} */ SELECT 1;", "block comment"},
            {"SELECT E'${a}';", "escape string literal"}, {"SELECT \"${a}\";", "quoted identifier"},
            {"DO $$ BEGIN PERFORM '${a}'; END $$;", "dollar-quoted body"}, {"SELECT '${a}';", gateb.db.MigrationScriptScanner.STRING}};
        for (String[] c : ctx) {
            var found = gateb.db.MigrationScriptScanner.placeholders(c[0]);
            check(found.size() == 1 && found.get(0).context().equals(c[1]) && found.get(0).name().equals("a"),
                    "placeholders: '" + c[0].replace('\n', '|') + "' -> " + c[1] + " " + found);
        }
        check(gateb.db.MigrationScriptScanner.placeholders("SELECT '${unterminated';").stream().anyMatch(x -> x.context().equals("unterminated placeholder")),
                "placeholders: unterminated placeholder reported");
        for (String bad : new String[] {"SET standard_conforming_strings = off;", "set local client_encoding to 'LATIN1';",
                "RESET ALL;", "SELECT set_config('standard_conforming_strings', 'off', true);", "SET NAMES 'LATIN1';",
                "ALTER DATABASE x SET standard_conforming_strings = off;", "SET SESSION backslash_quote = on;", "SET ROLE other;"}) {
            check(!gateb.db.MigrationScriptScanner.problems(bad).isEmpty(), "lexical/session setting refused: " + bad);
        }
        check(gateb.db.MigrationScriptScanner.problems("SET search_path = gas;").isEmpty(), "ordinary SET still admitted");
    }

    /** D4-40 FP-06 (GB-IR-05): the repair fixture's hard gates reject each false-pass route the review identified. */
    static void repairSettlementChecks() {
        String a = "0aaaaaaa-0000-4000-8000-000000000001";
        String r = "1aaaaaaa-0000-4000-8000-000000000001";
        String q = "2aaaaaaa-0000-4000-8000-000000000001";
        String id = "gas-pid/1;linux;boot=0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0;pid=4242;ticks=1";
        String good = "lockHeld=true refusal=" + a + ":_former_writer_not_excluded:_os-native_SAME:_kernel_start_ticks_equal state=COPYING x";
        List<String> e1 = List.of("2026-12-07T00:00:00Z E-1 check pid=4242 identity=" + id + " -> os-native SAME: kernel start ticks equal established=false");
        check(gateb.fo.RepairSettlementCheck.firstAttempt(good, a, r, 4242, id, e1).isEmpty(), "repair: the intended live-owner refusal passes");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt("lockHeld=true refusal=none state=COMPLETED x", a, r, 4242, id, e1).isEmpty(),
                "repair: a completed first attempt fails");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt("ERROR java.lang.IllegalStateException: boom", a, r, 4242, id, e1).isEmpty(),
                "repair: a generic error fails");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt(good.replace(a + ":_former_writer_not_excluded", a + ":_installation_not_READY"), a, r, 4242, id, e1).isEmpty(),
                "repair: an unrelated refusal reason fails");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt(good.replace("refusal=" + a, "refusal=" + r), a, r, 4242, id, e1).isEmpty(),
                "repair: a refusal of another operation fails");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt(good, a, r, 4243, id, e1).isEmpty(), "repair: E-1 of another pid is not attribution");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt(good, a, r, 4242, id, List.of()).isEmpty(), "repair: a missing E-1 observation fails");
        check(!gateb.fo.RepairSettlementCheck.firstAttempt(good, a, r, 4242, id,
                List.of(e1.get(0).replace("SAME: kernel", "REFUSE: identity unknown"))).isEmpty(), "repair: an E-1 REFUSE (unknown) is not the live-owner SAME");
        List<String> window = List.of("1\tt\tc\tBEGIN\t", "2\tt\tc\tEXEC\tUPDATE gas.file_operation SET effect_owner_instance = ?, x || []",
                "3\tt\tc\tEXEC\tINSERT INTO gas.file_operation_event (a) SELECT ? || [EFFECT_OWNER_RECLAIMED old_interval=x]",
                "4\tt\tc\tEXEC\tSELECT operation_id FROM gas.file_operation WHERE volume_id = ? AND target_path = ? AND target_created || []");
        check(gateb.fo.RepairSettlementCheck.prohibitedWrites(window).isEmpty(), "repair: token CAS, reclaim event and reads are not prohibited writes");
        for (String bad : new String[] {"UPDATE gas.quarantine_object SET detail = ? WHERE quarantine_id = ? || []",
                "INSERT INTO gas.unresolved_object (a) VALUES (?) || []", "UPDATE gas.file_operation SET target_created = false WHERE x || []",
                "UPDATE gas.file_operation SET state = ? WHERE operation_id = ? || []", "update gas.file_content set state = ? || []"}) {
            List<String> w = new ArrayList<>(window);
            w.add("5\tt\tc\tEXEC\t" + bad);
            check(gateb.fo.RepairSettlementCheck.prohibitedWrites(w).size() == 1, "repair: early prohibited write detected: " + bad);
        }
        String pre = "SELECT operation_id FROM gas.file_operation WHERE operation_id = ? AND effect_interval_id = ? FOR NO KEY UPDATE || [";
        String qUpd = "UPDATE gas.quarantine_object SET state = ?, detail = coalesce(?, detail), updated_at = clock_timestamp() WHERE quarantine_id = ? AND state = ? || [QUARANTINED, d, " + q + ", INTENDED]";
        String rel = "UPDATE gas.file_operation SET target_created = false, updated_at = clock_timestamp() WHERE volume_id = ? AND target_path = ? AND target_created AND operation_id IN (?, ?) || [v, p, " + a + ", " + r + "]";
        java.util.function.Function<List<String>, List<String>> st = sts -> gateb.fo.RepairSettlementCheck.settlement(
                List.of(new gateb.fo.FoAnalyzer.Tx("c", "t", sts, "COMMIT")), a, r, q);
        check(st.apply(List.of(pre + a + ", i1]", pre + r + ", i2]", qUpd, rel)).isEmpty(), "repair: the attributed settlement passes");
        check(!st.apply(List.of(pre + r + ", i2]", pre + a + ", i1]", qUpd, rel)).isEmpty(), "repair: a descending prefix fails");
        check(!st.apply(List.of(pre + r + ", i2]", qUpd, rel)).isEmpty(), "repair: an incomplete prefix fails");
        check(!st.apply(List.of("SELECT 1 || []", pre + a + ", i1]", pre + r + ", i2]", qUpd, rel)).isEmpty(), "repair: a statement before the prefix fails");
        check(!st.apply(List.of(pre + a + ", i1]", pre + r + ", i2]", qUpd)).isEmpty(), "repair: no release of A's claim in the transaction fails");
        check(!st.apply(List.of(pre + a + ", i1]", pre + r + ", i2]", qUpd.replace(q, "3aaaaaaa-0000-4000-8000-000000000001"), rel)).isEmpty(),
                "repair: a settlement of another quarantine entry is not attributed");
        check(!gateb.fo.RepairSettlementCheck.settlement(List.of(new gateb.fo.FoAnalyzer.Tx("c", "t",
                List.of(pre + a + ", i1]", pre + r + ", i2]", qUpd, rel), "ROLLBACK")), a, r, q).isEmpty(), "repair: a rolled-back settlement fails");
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

    /** D4-45: failures so far (the fixture entry point reports its world construction). */
    static int failures() {
        return failures;
    }

    /**
     * D4-45: a directory link {@code link} -> {@code target} (a symbolic link; on Windows without the privilege, a
     * junction through the built-in {@code mklink /J}). True when created.
     */
    static boolean directoryLink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
            return true;
        } catch (java.io.IOException | UnsupportedOperationException | SecurityException e) {
            if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")) {
                return false;
            }
            try {
                Process p = new ProcessBuilder("cmd.exe", "/c", "mklink", "/J", link.toString(), target.toString()).redirectErrorStream(true).start();
                p.getInputStream().readAllBytes();
                return p.waitFor() == 0 && Files.isDirectory(link);
            } catch (java.io.IOException | InterruptedException x) {
                return false;
            }
        }
    }

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAILED: " + what);
        } else if (what.startsWith("CP-04 ")) {
            System.out.println("ok: " + what); // D4-43 CP-04: individual synthetic-control results are reported
        }
    }

    static void guard() {
        check(!Au9Guard.evaluate(null, "D4-38").authorized(), "guard: absent record refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", null).authorized(), "guard: missing env refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", "D4-39").authorized(), "guard: mismatch refuses");
        check(!Au9Guard.evaluate("decision=D4-38\ndecision=D4-39\n", "D4-38").authorized(), "guard: two decisions refuse");
        check(!Au9Guard.evaluate("decision = D4-38\n", "D4-38").authorized(), "guard: malformed refuses");
        check(!Au9Guard.evaluate("decision=D4-38\n", "AUTHORIZED").authorized(), "guard: non-ID env refuses");
        // D4-46 Assignments 40 DA-3 / 44: the decision-level AU-9 authority is retired; even a matching pair refuses.
        check(!Au9Guard.evaluate("# AU-9\ndecision=D4-38\n", "D4-38").authorized(), "guard: retired AU-9 pair refuses (DA-3)");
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
    /** D4-41 CP-06 (FP-IR-01): the separate persistent-preparation guard, with SYNTHETIC records only. */
    static void persistentGuard() {
        String commit = "a".repeat(40);
        String proc = "b".repeat(64);
        String host = "c".repeat(64);
        String guestSha = "d".repeat(64);
        String build = "1".repeat(64);
        String scripts = "2".repeat(64);
        String jdk = "21.0.9+10-LTS";
        String inv = "gateb/vm/06-ExportEvidence.ps1";
        String ch = "synthetic-channel";
        String rec = String.join("\n", "# SYNTHETIC self-check record (never committed)", "record=PV-01", "owner_decision=D4-99",
                "classification=" + gateb.guard.PersistentGuard.CLASSIFICATION, "grants=" + gateb.guard.PersistentGuard.GRANTS,
                "stage=record", "generation=1", "implementation_commit=" + commit, "procedure_sha256=" + proc, "build_sha256=" + build,
                "scripts_sha256=" + scripts, "jdk=" + jdk, "host_machine_sha256=" + host,
                "guests=GAS-GateB-Linux:ubuntu-24.04:2:4096:40:" + guestSha + ",GAS-GateB-Windows:windows-server-2025:2:6144:80:unprovisioned",
                "media=ubuntu-24.04.iso:" + "e".repeat(64), "schedules=D-8-identity,D-8-linux-exclusion", "operations=record,resume",
                "workspace=F:\\GAS-GateB", "evidence=F:\\GAS-GateB\\evidence\\pv-01",
                "resources=workspace_gb=140,free_floor_gb=30,active_guests=1",
                "valid_from=2026-12-01T00:00:00Z", "valid_until=2026-12-31T00:00:00Z", "schedule_sha256=" + "5".repeat(64)) + "\n";
        String digest = gateb.guard.PersistentGuard.sha256(rec.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.time.Instant now = java.time.Instant.parse("2026-12-10T00:00:00Z");
        var ok = pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now, build, scripts, jdk, null);
        check(pv(rec, digest, ch, false, false, ok).authorized(), "persistent guard: synthetic in-scope record authorizes");
        java.util.function.BiConsumer<String, Boolean> refused = (label, auth) -> check(!auth, "persistent guard: " + label + " -> refused");
        refused.accept("absent record", pv(null, digest, ch, false, false, ok).authorized());
        refused.accept("digest mismatch", pv(rec, "0".repeat(64), ch, false, false, ok).authorized());
        refused.accept("no digest variable", pv(rec, null, ch, false, false, ok).authorized());
        refused.accept("AU-9 context present", pv(rec, digest, ch, true, false, ok).authorized());
        refused.accept("shakedown context present", pv(rec, digest, ch, false, true, ok).authorized());
        String[][] mutations = {{"record=PV-01", "record=PV-01\nrecord=PV-02", "duplicate key"}, {"record=PV-01", "record=D4-41", "AU-9-style id"},
            {"owner_decision=D4-99", "decision=D4-99", "decision= line"}, {"record=PV-01", "record=PV-01\nauthorization=D4-38", "authorization= line"},
            {"record=PV-01", "record=PV-01\nextra=1", "unknown key"}, {"operations=record,resume\n", "", "missing key"},
            {"classification=" + gateb.guard.PersistentGuard.CLASSIFICATION, "classification=GATE B EVIDENCE", "wrong classification"},
            {"valid_until=2026-12-31T00:00:00Z", "valid_until=2026-12-05T00:00:00Z", "expired"},
            {"valid_from=2026-12-01T00:00:00Z", "valid_from=2026-12-20T00:00:00Z", "not yet valid"},
            {"schedules=D-8-identity,D-8-linux-exclusion", "schedules=D-8-linux-exclusion", "schedule out of scope"},
            {"operations=record,resume", "operations=cleanup", "operation out of scope"},
            {"operations=record,resume", "operations=record,format-disk", "unknown operation"},
            {"resources=workspace_gb=140", "resources=workspace_gb=200", "resource ceiling over 140 GB"},
            {"evidence=F:\\GAS-GateB\\evidence\\pv-01", "evidence=C:\\Users\\x", "evidence outside the workspace"},
            {"evidence=F:\\GAS-GateB\\evidence\\pv-01", "evidence=F:\\GAS-GateB\\evidence\\..\\..\\x", "evidence path traversal"},
            {"GAS-GateB-Linux:ubuntu-24.04:2:4096:40:", "GAS-GateB-Linux:ubuntu-24.04:9:4096:40:", "malformed guest configuration"},
            {"grants=" + gateb.guard.PersistentGuard.GRANTS, "grants=everything", "grants widened"}};
        for (String[] m : mutations) {
            String bad = rec.replace(m[0], m[1]);
            String d = gateb.guard.PersistentGuard.sha256(bad.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            refused.accept(m[2], pv(bad, d, ch, false, false, ok).authorized());
        }
        refused.accept("other guest", pv(rec, digest, ch, false, false, pvRequest(
                "D-8-identity", "record", "GAS-GateB-Other", false, guestSha, commit, true, proc, now, build, scripts, jdk, null)).authorized());
        refused.accept("wrong guest machine", pv(rec, digest, ch, false, false, pvRequest(
                "D-8-identity", "record", "GAS-GateB-Linux", false, "f".repeat(64), commit, true, proc, now, build, scripts, jdk, null)).authorized());
        refused.accept("unprovisioned guest as executing machine", pv(rec, digest, ch, false, false,
                pvRequest("D-8-identity", "record", "GAS-GateB-Windows", false, guestSha, commit, true, proc, now, build, scripts, jdk, null)).authorized());
        refused.accept("other commit", pv(rec, digest, ch, false, false, pvRequest(
                "D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, "9".repeat(40), true, proc, now, build, scripts, jdk, null)).authorized());
        refused.accept("dirty tree", pv(rec, digest, ch, false, false, pvRequest(
                "D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, false, proc, now, build, scripts, jdk, null)).authorized());
        refused.accept("changed procedure", pv(rec, digest, ch, false, false, pvRequest(
                "D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, "0".repeat(64), now, build, scripts, jdk, null)).authorized());
        refused.accept("host-side operation on another host", pv(rec, digest, ch, false, false,
                pvRequest("D-8-identity", "record", "GAS-GateB-Linux", true, "f".repeat(64), commit, true, proc, now, build, scripts, jdk, null)).authorized());
        // D4-42 FC-05: independent channel, executable binding, two stages (SYNTHETIC records only)
        refused.accept("FC-05 caller environment as the digest channel", pv(rec, digest, "environment", false, false, ok).authorized());
        refused.accept("FC-05 no channel", pv(rec, digest, null, false, false, ok).authorized());
        java.util.function.Function<String[], gateb.guard.PersistentGuard.Request> rq = v -> pvRequest(v[0], v[1],
                v[2], Boolean.parseBoolean(v[3]), v[4], commit, true, proc, now, v[5], v[6], v[7], v[8]);
        refused.accept("FC-05 other build", pv(rec, digest, ch, false, false, rq.apply(new String[] {
                "D-8-identity", "record", "GAS-GateB-Linux", "false", guestSha, "9".repeat(64), scripts, jdk, null})).authorized());
        refused.accept("FC-05 unreadable build", pv(rec, digest, ch, false, false, rq.apply(new String[] {
                "D-8-identity", "record", "GAS-GateB-Linux", "false", guestSha, "unreadable", scripts, jdk, null})).authorized());
        refused.accept("FC-05 other scripts", pv(rec, digest, ch, false, false, rq.apply(new String[] {
                "D-8-identity", "record", "GAS-GateB-Linux", "false", guestSha, build, "9".repeat(64), jdk, null})).authorized());
        refused.accept("FC-05 other JDK", pv(rec, digest, ch, false, false, rq.apply(new String[] {
                "D-8-identity", "record", "GAS-GateB-Linux", "false", guestSha, build, scripts, "17.0.1", null})).authorized());
        String hostRec = rec.replace("operations=record,resume", "operations=record,resume,export");
        String hostDigest = gateb.guard.PersistentGuard.sha256(hostRec.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        check(pv(hostRec, hostDigest, ch, false, false, rq.apply(new String[] {
                null, "export", "GAS-GateB-Linux", "true", host, build, scripts, jdk, inv})).authorized(), "FC-05 host export invoked by a bound script authorizes");
        refused.accept("FC-05 host operation without an invoking script", pv(hostRec, hostDigest, ch, false, false,
                rq.apply(new String[] {null, "export", "GAS-GateB-Linux", "true", host, build, scripts, jdk, null})).authorized());
        refused.accept("FC-05 host operation invoked by a copy outside gateb/vm", pv(hostRec, hostDigest, ch,
                false, false, rq.apply(new String[] {null, "export", "GAS-GateB-Linux", "true", host, build, scripts, jdk,
                "F:/GAS-GateB/Scripts/06-ExportEvidence.ps1"})).authorized());
        String prov = rec.replace("stage=record", "stage=provision").replace("schedules=D-8-identity,D-8-linux-exclusion", "schedules=none")
                .replace("operations=record,resume", "operations=media,provision,setup")
                .replace(":2:4096:40:" + guestSha, ":2:4096:40:unprovisioned").replace("schedule_sha256=" + "5".repeat(64), "schedule_sha256=none");
        String provDigest = gateb.guard.PersistentGuard.sha256(prov.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        check(pv(prov, provDigest, ch, false, false, rq.apply(new String[] {
                null, "provision", "GAS-GateB-Linux", "true", host, build, scripts, jdk, "gateb/vm/03-CreateVms.ps1"})).authorized(),
                "FC-05 stage=provision authorizes host provisioning of an unprovisioned guest");
        refused.accept("FC-05 stage=provision with a guest-side recorder", pv(prov, provDigest, ch, false, false,
                rq.apply(new String[] {"D-8-identity", "record", "GAS-GateB-Linux", "false", guestSha, build, scripts, jdk, null})).authorized());
        String provRecord = prov.replace("operations=media,provision,setup", "operations=media,provision,record");
        refused.accept("FC-05 stage=provision listing a record operation", pv(provRecord,
                gateb.guard.PersistentGuard.sha256(provRecord.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false,
                rq.apply(new String[] {null, "provision", "GAS-GateB-Linux", "true", host, build, scripts, jdk, "gateb/vm/03-CreateVms.ps1"})).authorized());
        String provEnrolled = prov.replace(":2:4096:40:unprovisioned", ":2:4096:40:" + guestSha);
        refused.accept("FC-05 stage=provision with an already enrolled guest", pv(provEnrolled,
                gateb.guard.PersistentGuard.sha256(provEnrolled.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false,
                rq.apply(new String[] {null, "provision", "GAS-GateB-Linux", "true", host, build, scripts, jdk, "gateb/vm/03-CreateVms.ps1"})).authorized());
        String provSchedule = prov.replace("schedule_sha256=none", "schedule_sha256=" + "5".repeat(64));
        refused.accept("FC-05 D4-45 stage=provision naming an evidence schedule (the empty evidence contract is schedule_sha256=none)", pv(provSchedule,
                gateb.guard.PersistentGuard.sha256(provSchedule.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false,
                rq.apply(new String[] {null, "provision", "GAS-GateB-Linux", "true", host, build, scripts, jdk, "gateb/vm/03-CreateVms.ps1"})).authorized());
        String provExport = prov.replace("operations=media,provision,setup", "operations=media,provision,setup,authority,export");
        refused.accept("FC-05 D4-45 stage=provision listing authority or export", pv(provExport,
                gateb.guard.PersistentGuard.sha256(provExport.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false,
                rq.apply(new String[] {null, "provision", "GAS-GateB-Linux", "true", host, build, scripts, jdk, "gateb/vm/03-CreateVms.ps1"})).authorized());
        String recNone = rec.replace("schedule_sha256=" + "5".repeat(64), "schedule_sha256=none");
        refused.accept("FC-05 D4-45 stage=record with the empty evidence contract", pv(recNone,
                gateb.guard.PersistentGuard.sha256(recNone.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false, ok).authorized());
        String recProvision = rec.replace("operations=record,resume", "operations=record,provision");
        refused.accept("FC-05 stage=record listing provisioning", pv(recProvision,
                gateb.guard.PersistentGuard.sha256(recProvision.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false, ok).authorized());
        refused.accept("FC-05 clone not enrolled (its own machine digest)", pv(rec, digest, ch, false, false,
                rq.apply(new String[] {"D-8-identity", "record", "GAS-GateB-Linux", "false", "e".repeat(64), build, scripts, jdk, null})).authorized());
        check(gateb.guard.OwnerDigestChannel.parse("x", "  " + "a".repeat(64) + "\n").digest() != null
                && gateb.guard.OwnerDigestChannel.parse("x", "A".repeat(64)).digest() == null
                && gateb.guard.OwnerDigestChannel.parse("x", "a".repeat(64) + " " + "b".repeat(64)).digest() == null,
                "FC-05 channel values: exactly one lower-case SHA-256");
        // mutual exclusion with AU-9 and the shakedown guard
        check(!gateb.guard.Au9Guard.evaluate(rec, "D4-99").authorized(), "AU-9 refuses a persistent-preparation record (any variable)");
        check(!gateb.guard.Au9Guard.evaluate("decision=D4-99\nrecord=PV-01\n", "D4-99").authorized(), "AU-9 refuses a record carrying PV fields");
        check(!gateb.guard.ShakedownGuard.evaluate(rec, digest).authorized(), "the shakedown guard refuses a persistent record");
        check(!gateb.guard.PersistentGuard.RECORD.equals(gateb.guard.Au9Guard.RECORD) && !gateb.guard.PersistentGuard.ENV.equals(gateb.guard.Au9Guard.ENV)
                && !gateb.guard.PersistentGuard.RECORD.equals(gateb.guard.ShakedownGuard.RECORD), "persistent record and variable are distinct from AU-9 and shakedown");
        check(!gateb.guard.PersistentGuard.contextPresent(Path.of("..")) || System.getenv(gateb.guard.PersistentGuard.ENV) != null,
                "this checkout holds no persistent-preparation record");
        check(!Files.exists(Path.of("..").resolve(gateb.guard.PersistentGuard.RECORD)), "no operative persistent record is committed");
        check(gateb.guard.Au9Guard.PERSISTENT_RECORD.equals(gateb.guard.PersistentGuard.RECORD)
                && gateb.guard.Au9Guard.PERSISTENT_ENV.equals(gateb.guard.PersistentGuard.ENV), "AU-9's persistent-context constants equal the persistent guard's");
    }


    // ---- D4-43 CP-04 (FP-IR-01, GAS-P4-012): SYNTHETIC authority, client, medium and binding controls -------------

    /** A full request for the synthetic controls: generation floor 0, build stamp equal to the sources. */
    static gateb.guard.PersistentGuard.Request pvRequest(String schedule, String op, String guest, boolean host, String machine, String head,
                                                          boolean clean, String proc, java.time.Instant now, String build, String scripts, String jdk,
                                                          String inv) {
        return new gateb.guard.PersistentGuard.Request(schedule, op, guest, host, machine, head, clean, proc, now, build, scripts, jdk, inv, 0,
                "3".repeat(64), "3".repeat(64));
    }

    /** Evaluation with, on the guest side, a valid synthetic authority medium for the requested guest built from the record. */
    static gateb.guard.PersistentGuard.Verdict pv(String rec, String digest, String ch, boolean au9, boolean sd, gateb.guard.PersistentGuard.Request rq) {
        byte[] b = rec == null ? null : rec.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return gateb.guard.PersistentGuard.evaluate(b, digest, ch, au9, sd, rq, rq.hostSide() || rec == null ? null : syntheticMedium(rec, rq.guest()));
    }

    static Map<String, String> lenient(String rec) {
        Map<String, String> r = new java.util.LinkedHashMap<>();
        for (String l : rec.split("\n")) {
            int eq = l.indexOf('=');
            if (eq > 0 && !l.startsWith("#")) {
                r.putIfAbsent(l.substring(0, eq), l.substring(eq + 1));
            }
        }
        return r;
    }

    static gateb.guard.OwnerDigestChannel.Medium syntheticMedium(String rec, String guest) {
        byte[] b = rec.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String sha = gateb.guard.PersistentGuard.sha256(b);
        String d = gateb.guard.OwnerDigestChannel.descriptor(lenient(rec), guest, sha);
        return new gateb.guard.OwnerDigestChannel.Medium(gateb.guard.OwnerDigestChannel.parseDescriptor(d), b,
                gateb.guard.PersistentGuard.sha256(d.getBytes(java.nio.charset.StandardCharsets.US_ASCII)), "synthetic");
    }

    static gateb.guard.OwnerDigestChannel.Medium withDescriptor(gateb.guard.OwnerDigestChannel.Medium m, String key, String value) {
        Map<String, String> d = new java.util.LinkedHashMap<>(m.descriptor());
        d.put(key, value);
        return new gateb.guard.OwnerDigestChannel.Medium(d, m.record(), m.descriptorSha256(), m.root());
    }

    /** Writes a synthetic medium tree (GASPV/...) under {@code root}. */
    static Path writeMedium(Path root, String rec, String guest, String pvOverride) throws java.io.IOException {
        Path d = Files.createDirectories(root.resolve("GASPV"));
        byte[] b = rec.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String sha = gateb.guard.PersistentGuard.sha256(b);
        Files.write(d.resolve("PERSISTENT-PREPARATION.authorization"), b);
        Files.writeString(d.resolve("PV.sha256"), (pvOverride == null ? sha : pvOverride) + "\n");
        Files.writeString(d.resolve("MEDIUM.txt"), gateb.guard.OwnerDigestChannel.descriptor(lenient(rec), guest, sha));
        return root;
    }

    static gateb.guard.OwnerDigestChannel.Outcome child(java.time.Duration deadline, int cap, Path image, String... args) {
        List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-cp",
                System.getProperty("java.class.path"), "gateb.selfcheck.ChildFixture"));
        cmd.addAll(List.of(args));
        return gateb.guard.OwnerDigestChannel.runBounded(cmd, new java.util.HashMap<>(System.getenv()), deadline, java.time.Duration.ofSeconds(15), cap, image);
    }

    static void cp04Authority() throws Exception {
        // D4-43 CP-04: every persistent recorder and host operation is admitted through PersistentRequests.admit (high-water
        // mark, admission line); no caller outside it reaches PersistentGuard.require directly.
        Path repoRoot = Path.of("..").toAbsolutePath().normalize();
        List<String> bypass = new ArrayList<>();
        for (String tree : List.of("gateb/src", "gateb/harness")) {
            try (var w = Files.walk(repoRoot.resolve(tree))) {
                for (Path f : w.filter(x -> x.toString().endsWith(".java")).toList()) {
                    if (!f.getFileName().toString().equals("PersistentRequests.java") && Files.readString(f).contains("PersistentGuard.require(")) {
                        bypass.add(repoRoot.relativize(f).toString());
                    }
                }
            }
        }
        check(bypass.isEmpty(), "CP-04 every persistent recorder is admitted through PersistentRequests.admit (direct PersistentGuard.require: " + bypass + ")");
        String commit = "a".repeat(40);
        String proc = "b".repeat(64);
        String host = "c".repeat(64);
        String guestSha = "d".repeat(64);
        String build = "1".repeat(64);
        String scripts = "2".repeat(64);
        String jdk = "21.0.9+10-LTS";
        String ch = "synthetic-channel";
        String rec = String.join("\n", "# SYNTHETIC CP-04 record (never committed)", "record=PV-02", "owner_decision=D4-99",
                "classification=" + gateb.guard.PersistentGuard.CLASSIFICATION, "grants=" + gateb.guard.PersistentGuard.GRANTS,
                "stage=record", "generation=3", "implementation_commit=" + commit, "procedure_sha256=" + proc, "build_sha256=" + build,
                "scripts_sha256=" + scripts, "jdk=" + jdk, "host_machine_sha256=" + host,
                "guests=GAS-GateB-Linux:ubuntu-24.04:2:4096:40:" + guestSha + ",GAS-GateB-Windows:windows-server-2025:2:6144:80:" + "e".repeat(64),
                "media=ubuntu-24.04.iso:" + "e".repeat(64), "schedules=D-8-identity", "operations=authority,record,export,cleanup",
                "workspace=F:\\GAS-GateB", "evidence=F:\\GAS-GateB\\Evidence", "resources=workspace_gb=140,free_floor_gb=30,active_guests=1",
                "valid_from=2026-12-01T00:00:00Z", "valid_until=2026-12-31T00:00:00Z", "schedule_sha256=" + "5".repeat(64)) + "\n";
        byte[] recBytes = rec.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String digest = gateb.guard.PersistentGuard.sha256(recBytes);
        java.time.Instant now = java.time.Instant.parse("2026-12-10T00:00:00Z");
        var guestRq = pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now, build, scripts, jdk, null);
        var medium = syntheticMedium(rec, "GAS-GateB-Linux");
        java.util.function.BiConsumer<String, gateb.guard.PersistentGuard.Verdict> refused = (label, v) ->
                check(!v.authorized(), "CP-04 " + label + " -> refused (" + v.detail().replace("PERSISTENT PREPARATION GUARD: REFUSED. ", "") + ")");
        java.util.function.BiFunction<gateb.guard.PersistentGuard.Request, gateb.guard.OwnerDigestChannel.Medium, gateb.guard.PersistentGuard.Verdict> ev =
                (rq, m) -> gateb.guard.PersistentGuard.evaluate(recBytes, digest, ch, false, false, rq, m);

        // exact validated-byte handoff; record swap after validation
        var ok = ev.apply(guestRq, medium);
        check(ok.authorized() && java.util.Arrays.equals(ok.recordBytes(), recBytes) && digest.equals(ok.recordSha256())
                && ok.detail().contains("medium descriptor sha256 " + medium.descriptorSha256()),
                "CP-04 exact handoff: the authorizing verdict carries exactly the admitted bytes, their digest and the medium");
        byte[] swapped = rec.replace("schedules=D-8-identity", "schedules=V-H-5").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        check(!java.util.Arrays.equals(ok.recordBytes(), swapped) && gateb.guard.PersistentGuard.sha256(ok.recordBytes()).equals(digest),
                "CP-04 record swap after validation: the handed-over bytes are the validated ones, not the later file");
        ok.recordBytes()[0] ^= 1;
        check(gateb.guard.PersistentGuard.sha256(ev.apply(guestRq, medium).recordBytes()).equals(digest), "CP-04 the verdict's bytes are a copy");
        refused.accept("swapped record against the approved digest", gateb.guard.PersistentGuard.evaluate(swapped, digest, ch, false, false, guestRq, medium));
        byte[] bad = {(byte) 0xC3, (byte) 0x28};
        refused.accept("malformed UTF-8 record", gateb.guard.PersistentGuard.evaluate(bad, gateb.guard.PersistentGuard.sha256(bad), ch, false, false, guestRq, medium));
        refused.accept("wrong owner digest", gateb.guard.PersistentGuard.evaluate(recBytes, "0".repeat(64), ch, false, false, guestRq, medium));

        // guest medium binding
        refused.accept("guest recorder without an authority medium", ev.apply(guestRq, null));
        refused.accept("record-to-medium substitution", ev.apply(guestRq, new gateb.guard.OwnerDigestChannel.Medium(medium.descriptor(), swapped,
                medium.descriptorSha256(), "synthetic")));
        refused.accept("medium for another guest", ev.apply(guestRq, withDescriptor(medium, "guest", "GAS-GateB-Windows")));
        refused.accept("medium for another record identity", ev.apply(guestRq, withDescriptor(medium, "record", "PV-01")));
        refused.accept("medium with a stale generation", ev.apply(guestRq, withDescriptor(medium, "generation", "2")));
        refused.accept("medium for another stage", ev.apply(guestRq, withDescriptor(medium, "stage", "provision")));
        refused.accept("medium with a wrong record digest", ev.apply(guestRq, withDescriptor(medium, "record_sha256", "0".repeat(64))));
        refused.accept("medium naming another enrolled machine", ev.apply(guestRq, withDescriptor(medium, "guest_machine", "e".repeat(64))));
        refused.accept("medium with another expiry", ev.apply(guestRq, withDescriptor(medium, "valid_until", "2027-12-31T00:00:00Z")));
        refused.accept("wrong guest (medium and request for an unnamed guest)", ev.apply(pvRequest("D-8-identity", "record", "GAS-GateB-Other",
                false, guestSha, commit, true, proc, now, build, scripts, jdk, null), withDescriptor(medium, "guest", "GAS-GateB-Other")));

        // generation and expiry
        java.util.function.IntFunction<gateb.guard.PersistentGuard.Request> floor = g -> new gateb.guard.PersistentGuard.Request("D-8-identity",
                "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now, build, scripts, jdk, null, g, "3".repeat(64), "3".repeat(64));
        check(ev.apply(floor.apply(3), medium).authorized(), "CP-04 generation equal to the machine's high-water mark is admitted");
        refused.accept("stale authorization generation (machine already admitted 4)", ev.apply(floor.apply(4), medium));
        refused.accept("expired authorization", ev.apply(pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc,
                java.time.Instant.parse("2027-01-01T00:00:00Z"), build, scripts, jdk, null), medium));
        String noGen = rec.replace("generation=3\n", "");
        refused.accept("record without a generation", gateb.guard.PersistentGuard.evaluate(noGen.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                gateb.guard.PersistentGuard.sha256(noGen.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ch, false, false, guestRq, medium));
        refused.accept("wrong operation (resume not in scope)", ev.apply(pvRequest("D-8-identity", "resume", "GAS-GateB-Linux", false, guestSha,
                commit, true, proc, now, build, scripts, jdk, null), medium));
        refused.accept("hosted/persistent/formal conflict (AU-9 context)", gateb.guard.PersistentGuard.evaluate(recBytes, digest, ch, true, false, guestRq, medium));
        refused.accept("hosted/persistent/formal conflict (shakedown context)", gateb.guard.PersistentGuard.evaluate(recBytes, digest, ch, false, true, guestRq, medium));

        // actual execution binding
        java.util.function.BiFunction<String, String, gateb.guard.PersistentGuard.Request> stamp = (src, st) -> new gateb.guard.PersistentGuard.Request(
                "D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now, build, scripts, jdk, null, 0, src, st);
        refused.accept("stale compiled artifact (stamp from other sources)", ev.apply(stamp.apply("3".repeat(64), "4".repeat(64)), medium));
        refused.accept("compiled artifact without a stamp", ev.apply(stamp.apply("3".repeat(64), "absent"), medium));
        refused.accept("unreadable sources", ev.apply(stamp.apply("unreadable", "unreadable"), medium));
        refused.accept("classes loaded from a JAR (no class tree)", ev.apply(pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha,
                commit, true, proc, now, "unreadable", scripts, jdk, null), medium));
        refused.accept("wrong JDK", ev.apply(pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now, build,
                scripts, "21.0.1+1", null), medium));
        refused.accept("stale scripts tree", ev.apply(pvRequest("D-8-identity", "record", "GAS-GateB-Linux", false, guestSha, commit, true, proc, now,
                build, "9".repeat(64), jdk, null), medium));
        var hostRq = pvRequest(null, "export", "GAS-GateB-Linux", true, host, commit, true, proc, now, build, scripts, jdk, "gateb/vm/06-ExportEvidence.ps1");
        check(ev.apply(hostRq, null).authorized(), "CP-04 host export by a bound script authorizes (no medium on the host side)");
        refused.accept("direct entry without an invoking script", ev.apply(pvRequest(null, "export", "GAS-GateB-Linux", true, host, commit, true, proc,
                now, build, scripts, jdk, null), null));
        refused.accept("copied invoking script (nested path)", ev.apply(pvRequest(null, "export", "GAS-GateB-Linux", true, host, commit, true, proc,
                now, build, scripts, jdk, "gateb/vm/copies/06-ExportEvidence.ps1"), null));
        refused.accept("copied invoking script (outside the checkout)", ev.apply(pvRequest(null, "export", "GAS-GateB-Linux", true, host, commit, true,
                proc, now, build, scripts, jdk, "unresolvable:C:/Temp/06-ExportEvidence.ps1"), null));
        refused.accept("wrong cleanup resource (guest not named)", ev.apply(pvRequest(null, "cleanup", "GAS-GateB-Other", true, host, commit, true, proc,
                now, build, scripts, jdk, "gateb/vm/09-Cleanup.ps1"), null));
        String guestMed = gateb.guard.OwnerDigestChannel.descriptor(lenient(rec), "GAS-GateB-Linux", digest);
        check(guestMed.equals("medium_format=1\nrecord=PV-02\ngeneration=3\nstage=record\nguest=GAS-GateB-Linux\nguest_machine=" + guestSha
                + "\nrecord_sha256=" + digest + "\nvalid_until=2026-12-31T00:00:00Z\n") && gateb.guard.OwnerDigestChannel.parseDescriptor(guestMed) != null
                && gateb.guard.OwnerDigestChannel.parseDescriptor(guestMed + "extra=1\n") == null
                && gateb.guard.OwnerDigestChannel.parseDescriptor(guestMed.replace("medium_format=1", "medium_format=2")) == null,
                "CP-04 medium descriptor: one exact format (extra or unknown-format descriptors refused)");

        // guest media admission over synthetic optical roots
        Path base = Files.createTempDirectory("gateb-cp04-media");
        try {
            Path a = writeMedium(base.resolve("a"), rec, "GAS-GateB-Linux", null);
            Path b2 = writeMedium(base.resolve("b"), rec, "GAS-GateB-Linux", null);
            Path other = writeMedium(base.resolve("c"), rec.replace("PV-02", "PV-03"), "GAS-GateB-Linux", null);
            Path selfBad = writeMedium(base.resolve("d"), rec, "GAS-GateB-Linux", "f".repeat(64));
            Path noDesc = writeMedium(base.resolve("e"), rec, "GAS-GateB-Linux", null);
            Files.delete(noDesc.resolve("GASPV/MEDIUM.txt"));
            var C = (java.util.function.BiFunction<Path, String, gateb.guard.OwnerDigestChannel.Candidate>) gateb.guard.OwnerDigestChannel.Candidate::new;
            var single = gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(a, "GASPV")));
            check(single.digest() != null && single.medium() != null && ev.apply(guestRq, single.medium()).authorized(),
                    "CP-04 exactly one consistent medium is admitted and binds the record");
            java.util.function.BiConsumer<String, gateb.guard.OwnerDigestChannel.Reading> mref = (label, r) ->
                    check(r.digest() == null && r.medium() == null, "CP-04 " + label + " -> refused (" + r.detail() + ")");
            mref.accept("missing authority medium", gateb.guard.OwnerDigestChannel.admitMedia(List.of()));
            var two = gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(a, "GASPV"), C.apply(b2, "GASPV")));
            mref.accept("multiple eligible media", two);
            var dis = gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(a, "GASPV"), C.apply(other, "GASPV")));
            check(dis.digest() == null && dis.detail().contains("disagree"), "CP-04 disagreeing media -> refused (" + dis.detail() + ")");
            mref.accept("wrong medium identity (volume label)", gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(a, "OTHER"))));
            mref.accept("medium disagreeing with itself", gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(selfBad, "GASPV"))));
            mref.accept("medium without a descriptor", gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(noDesc, "GASPV"))));
            var otherRec = gateb.guard.OwnerDigestChannel.admitMedia(List.of(C.apply(other, "GASPV")));
            refused.accept("consistent medium of another record (substitution)", ev.apply(guestRq, otherRec.medium()));
        } finally {
            try (var w = Files.walk(base)) {
                for (Path q : w.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(q);
                }
            }
        }

        // host client: origin, environment, configuration, endpoint, response
        var OO = (java.util.function.Function<Object[], gateb.guard.OwnerDigestChannel.ObjectObservation>) o ->
                new gateb.guard.OwnerDigestChannel.ObjectObservation((String) o[0], (Boolean) o[1], (Boolean) o[2], (String) o[3], List.of((String[]) o[4]));
        List<gateb.guard.OwnerDigestChannel.ObjectObservation> good = List.of(
                OO.apply(new Object[] {"C:\\Program Files\\GitHub CLI\\gh.exe", true, false, "BUILTIN\\Administrators", new String[] {"NT AUTHORITY\\SYSTEM:[WRITE_DATA]"}}),
                OO.apply(new Object[] {"C:\\Program Files\\GitHub CLI", false, false, "NT AUTHORITY\\SYSTEM", new String[] {}}),
                OO.apply(new Object[] {"C:\\Program Files", false, false, "NT SERVICE\\TrustedInstaller", new String[] {}}),
                OO.apply(new Object[] {"C:\\", false, false, "NT SERVICE\\TrustedInstaller", new String[] {}}));
        check(gateb.guard.OwnerDigestChannel.originProblems(good).isEmpty(), "CP-04 trusted CLI origin chain admitted");
        java.util.function.BiConsumer<String, List<String>> pref = (label, p) -> check(!p.isEmpty(), "CP-04 " + label + " -> refused (" + p + ")");
        List<gateb.guard.OwnerDigestChannel.ObjectObservation> userOwned = new ArrayList<>(good);
        userOwned.set(0, OO.apply(new Object[] {"C:\\Program Files\\GitHub CLI\\gh.exe", true, false, "HOST\\someone", new String[] {}}));
        pref.accept("untrusted CLI origin (user-owned executable)", gateb.guard.OwnerDigestChannel.originProblems(userOwned));
        List<gateb.guard.OwnerDigestChannel.ObjectObservation> writable = new ArrayList<>(good);
        writable.set(1, OO.apply(new Object[] {"C:\\Program Files\\GitHub CLI", false, false, "NT AUTHORITY\\SYSTEM", new String[] {"BUILTIN\\Users:[WRITE_DATA]"}}));
        pref.accept("untrusted CLI origin (users may add files beside it)", gateb.guard.OwnerDigestChannel.originProblems(writable));
        List<gateb.guard.OwnerDigestChannel.ObjectObservation> linked = new ArrayList<>(good);
        linked.set(1, OO.apply(new Object[] {"C:\\Program Files\\GitHub CLI", false, true, "NT AUTHORITY\\SYSTEM", new String[] {}}));
        pref.accept("untrusted CLI origin (junction in the chain)", gateb.guard.OwnerDigestChannel.originProblems(linked));
        pref.accept("unobservable CLI origin", gateb.guard.OwnerDigestChannel.originProblems(List.of()));
        String home = "C:\\Users\\owner";
        Map<String, String> cleanEnv = Map.of("APPDATA", home + "\\AppData\\Roaming", "SystemRoot", "C:\\Windows", "PATH", "C:\\evil");
        check(gateb.guard.OwnerDigestChannel.environmentProblems(cleanEnv, home).isEmpty(), "CP-04 a caller environment without overrides is admitted");
        for (String k : List.of("GH_HOST", "GH_TOKEN", "GH_CONFIG_DIR", "HTTPS_PROXY", "https_proxy", "SSL_CERT_FILE", "GH_REPO", "GH_DEBUG")) {
            Map<String, String> e = new java.util.HashMap<>(cleanEnv);
            e.put(k, "secret-value-never-reported");
            List<String> p = gateb.guard.OwnerDigestChannel.environmentProblems(e, home);
            check(!p.isEmpty() && !String.join(";", p).contains("secret-value"), "CP-04 endpoint/credential/configuration substitution via " + k
                    + " -> refused, value not reported");
        }
        Map<String, String> relocated = new java.util.HashMap<>(cleanEnv);
        relocated.put("APPDATA", "C:\\Temp\\fake");
        pref.accept("relocated CLI configuration (APPDATA)", gateb.guard.OwnerDigestChannel.environmentProblems(relocated, home));
        pref.accept("transport redirection in the CLI configuration", gateb.guard.OwnerDigestChannel.configProblems("version: 1\nhttp_unix_socket: /tmp/s\n"));
        check(gateb.guard.OwnerDigestChannel.configProblems("version: 1\nhttp_unix_socket:\nprompt: enabled\n").isEmpty(),
                "CP-04 default CLI configuration admitted");
        Map<String, String> childEnv = gateb.guard.OwnerDigestChannel.childEnvironment(Map.of("GH_TOKEN", "t", "SystemRoot", "C:\\Windows",
                "PATH", "C:\\evil", "APPDATA", "a"));
        check(!childEnv.containsKey("GH_TOKEN") && childEnv.get("PATH").equals("C:\\Windows\\System32") && "1".equals(childEnv.get("GH_PROMPT_DISABLED")),
                "CP-04 child environment: allow-listed, no caller PATH, no token override");
        java.util.function.Function<String, gateb.guard.OwnerDigestChannel.Outcome> exited = out ->
                new gateb.guard.OwnerDigestChannel.Outcome(gateb.guard.OwnerDigestChannel.Status.EXITED, 0, out, true, "exited 0");
        check(digest.equals(gateb.guard.OwnerDigestChannel.classifyVariable(exited.apply(gateb.guard.PersistentGuard.HOST_VARIABLE + "\t" + digest + "\n")).digest()),
                "CP-04 a well-formed response naming the variable is admitted");
        java.util.function.BiConsumer<String, gateb.guard.OwnerDigestChannel.Reading> href = (label, r) ->
                check(r.digest() == null, "CP-04 " + label + " -> refused (" + r.detail() + ")");
        href.accept("wrong authority source (another variable)", gateb.guard.OwnerDigestChannel.classifyVariable(exited.apply("OTHER_VAR\t" + digest + "\n")));
        href.accept("ambiguous response (two lines)", gateb.guard.OwnerDigestChannel.classifyVariable(exited.apply(
                gateb.guard.PersistentGuard.HOST_VARIABLE + "\t" + digest + "\n" + gateb.guard.PersistentGuard.HOST_VARIABLE + "\t" + digest + "\n")));
        href.accept("malformed response", gateb.guard.OwnerDigestChannel.classifyVariable(exited.apply(digest + "\n")));
        href.accept("empty response", gateb.guard.OwnerDigestChannel.classifyVariable(exited.apply("")));
        href.accept("failed query", gateb.guard.OwnerDigestChannel.classifyVariable(new gateb.guard.OwnerDigestChannel.Outcome(
                gateb.guard.OwnerDigestChannel.Status.EXITED, 1, "", true, "exited 1")));
        href.accept("timed-out query", gateb.guard.OwnerDigestChannel.classifyVariable(new gateb.guard.OwnerDigestChannel.Outcome(
                gateb.guard.OwnerDigestChannel.Status.TIMED_OUT, -1, null, true, "timeout")));
        check(gateb.guard.OwnerDigestChannel.loginProblem(exited.apply(gateb.guard.OwnerDigestChannel.OWNER_LOGIN + "\n")) == null
                && gateb.guard.OwnerDigestChannel.loginProblem(exited.apply("someone-else\n")) != null,
                "CP-04 only the owner's authenticated identity is admitted");

        // bounded execution with a real child process: timeout, retirement, stale output, truncation
        String line = gateb.guard.PersistentGuard.HOST_VARIABLE + "\\t" + digest;
        var normal = child(java.time.Duration.ofSeconds(60), 4096, null, "print", line);
        check(normal.status() == gateb.guard.OwnerDigestChannel.Status.EXITED
                && digest.equals(gateb.guard.OwnerDigestChannel.classifyVariable(normal).digest()), "CP-04 bounded child: normal response admitted");
        long t0 = System.nanoTime();
        var late = child(java.time.Duration.ofSeconds(3), 4096, null, "late", line, "120");
        long took = (System.nanoTime() - t0) / 1_000_000_000L;
        check(late.status() == gateb.guard.OwnerDigestChannel.Status.TIMED_OUT && late.output() == null && late.retired() && took < 60
                && gateb.guard.OwnerDigestChannel.classifyVariable(late).digest() == null,
                "CP-04 CLI timeout: a response printed before the deadline is discarded, the process retired within its own bound (" + late.detail() + ")");
        var after = child(java.time.Duration.ofSeconds(60), 4096, null, "print", "OTHER_VAR\\t" + "0".repeat(64));
        check(gateb.guard.OwnerDigestChannel.classifyVariable(after).digest() == null,
                "CP-04 stale output: a later request never sees the timed-out request's response");
        var flood = child(java.time.Duration.ofSeconds(60), 4096, null, "flood", "100000");
        check(flood.status() == gateb.guard.OwnerDigestChannel.Status.TRUNCATED && flood.output() == null, "CP-04 oversized response discarded");
        var image = child(java.time.Duration.ofSeconds(60), 4096, Path.of("C:\\Program Files\\GitHub CLI\\gh.exe"), "print", line);
        check(image.status() == gateb.guard.OwnerDigestChannel.Status.WRONG_IMAGE || ProcessHandle.current().info().command().isEmpty(),
                "CP-04 substituted executable image refused (" + image.detail() + ")");
        // Windows path text on every build platform (a Windows path is never absolute under Linux Path semantics).
        check(gateb.guard.OwnerDigestChannel.GH.toString().equals("C:\\Program Files\\GitHub CLI\\gh.exe"),
                "CP-04 the CLI path is fixed and absolute (no PATH or ProgramFiles resolution)");
        check(gateb.identity.PersistentRequests.highWater(Path.of("no-such-high-water-file")) == 0, "CP-04 no high-water file: generation floor 0");
        Path hw = Files.createTempFile("gateb-hw", ".txt");
        try {
            Files.writeString(hw, "2 PV-01 x t\n5 PV-02 y t\n3 PV-02 z t\n");
            boolean max = gateb.identity.PersistentRequests.highWater(hw) == 5;
            Files.writeString(hw, "garbage\n");
            check(max && gateb.identity.PersistentRequests.highWater(hw) == Integer.MAX_VALUE,
                    "CP-04 high-water mark: highest admitted generation; a malformed mark fails closed");
        } finally {
            Files.deleteIfExists(hw);
        }
    }

    /** D4-41 CP-05 (GAS-P4-010): formal fail-closed prerequisite eligibility; labelled diagnostic continuation. */
    static void eligibility() {
        var matrix = gateb.run.Matrix.items();
        java.util.function.BiFunction<String, String, gateb.run.Eligibility.ItemResult> pass = (item, cell) ->
                new gateb.run.Eligibility.ItemResult(item, cell, gateb.run.Eligibility.Status.PASS, List.of());
        Map<String, gateb.run.Eligibility.ItemResult> all = new java.util.HashMap<>();
        for (String it : List.of("P1", "P2", "V-R", "V-H", "F-T")) {
            all.put(it, pass.apply(it, "L16"));
        }
        var formal = gateb.run.RunMode.Kind.PROOF;
        var diag = gateb.run.RunMode.Kind.SHAKEDOWN;
        check(gateb.run.Eligibility.decide(formal, "Proof 1", "L16", all).execute(), "eligibility: formal, all prerequisites PASS -> executes");
        for (var st : gateb.run.Eligibility.Status.values()) {
            if (st == gateb.run.Eligibility.Status.PASS) {
                continue;
            }
            Map<String, gateb.run.Eligibility.ItemResult> m = new java.util.HashMap<>(all);
            m.put("V-H", new gateb.run.Eligibility.ItemResult("V-H", "L16", st, List.of("5=" + st)));
            var f = gateb.run.Eligibility.decide(formal, "Proof 1", "L16", m);
            check(!f.execute() && f.basis().contains("V-H=" + st), "eligibility: formal, prerequisite " + st + " -> dependent NOT RUN");
            var d = gateb.run.Eligibility.decide(diag, "Proof 1", "L16", m);
            boolean stops = st == gateb.run.Eligibility.Status.FAIL || st == gateb.run.Eligibility.Status.INVALID;
            check(d.execute() != stops && !d.readinessInference() && (stops || d.basis().startsWith(gateb.run.Eligibility.NO_READINESS)),
                    "eligibility: diagnostic, prerequisite " + st + (stops ? " -> stop" : " -> labelled continuation, no readiness inference"));
        }
        Map<String, gateb.run.Eligibility.ItemResult> missing = new java.util.HashMap<>(all);
        missing.remove("P2");
        check(!gateb.run.Eligibility.decide(formal, "Proof 1", "L16", missing).execute(), "eligibility: formal, missing prerequisite record -> NOT RUN");
        Map<String, gateb.run.Eligibility.ItemResult> wrongCell = new java.util.HashMap<>(all);
        wrongCell.put("P2", pass.apply("P2", "L18"));
        var wc = gateb.run.Eligibility.decide(formal, "Proof 1", "L16", wrongCell);
        check(!wc.execute() && wc.basis().contains("record of cell L18"), "eligibility: formal, another cell's PASS is not evidence here");
        check(gateb.run.Eligibility.decide(formal, "P1", "L16", Map.of()).execute(), "eligibility: an item without prerequisites is independent");
        check(gateb.run.Eligibility.decide(formal, "12.1", "L16", Map.of("P1", pass.apply("P1", "L16"))).execute()
                && !gateb.run.Eligibility.decide(formal, "12.1", "L16", Map.of("P2", pass.apply("P2", "L16"))).execute(),
                "eligibility: only the applicable prerequisites matter (12.1 after P1)");
        check(gateb.run.Eligibility.APPROVED_PRIOR_EVIDENCE.isEmpty(), "eligibility: no prior evidence is approved for formal use");
        // item status: exemptions explicit; absent records never exempt
        List<gateb.run.Eligibility.CaseResult> vh = new ArrayList<>();
        for (String c : List.of("1", "3", "4")) {
            vh.add(new gateb.run.Eligibility.CaseResult(c, "OBSERVED-PASS", ""));
        }
        vh.add(new gateb.run.Eligibility.CaseResult("2", "OBSERVED-NOT-RUN", "Windows-only"));
        vh.add(new gateb.run.Eligibility.CaseResult("5", "OBSERVED-NOT-RUN", "owner-hosted"));
        var lin = gateb.run.Eligibility.status("V-H", "L16", vh, matrix);
        check(lin.status() == gateb.run.Eligibility.Status.NOT_RUN && lin.openCases().equals(List.of("5=NOT_RUN")),
                "eligibility: V-H on Linux: case 2 exempt (plan scope), owner-VM case 5 NOT exempt (" + lin.openCases() + ")");
        var win = gateb.run.Eligibility.status("V-H", "W16", vh, matrix);
        check(win.openCases().contains("2=NOT_RUN"), "eligibility: V-H 2 is not exempt on a Windows cell");
        check(gateb.run.Eligibility.status("P1", "L16", List.of(), matrix).status() == gateb.run.Eligibility.Status.MISSING,
                "eligibility: no records -> MISSING (never inferred)");
        var withDiag = gateb.run.Eligibility.status("P1", "L16", List.of(new gateb.run.Eligibility.CaseResult("1", "OBSERVED-PASS", ""),
                new gateb.run.Eligibility.CaseResult("x (diagnostic)", "OBSERVED-FAIL", ""),
                new gateb.run.Eligibility.CaseResult("prerequisites", "OBSERVED-INCONCLUSIVE", "")), matrix);
        check(withDiag.status() == gateb.run.Eligibility.Status.PASS, "eligibility: labelled diagnostics and the prerequisites record are excluded");
        String au7 = matrix.get("Proof 1").stream().filter(c -> c.state() == gateb.run.Matrix.State.DEFERRED_AU7).map(gateb.run.Matrix.Case::id)
                .findFirst().orElse(null);
        check(au7 != null && gateb.run.Eligibility.status("Proof 1", "L16", List.of(new gateb.run.Eligibility.CaseResult("(a)", "PASS", ""),
                new gateb.run.Eligibility.CaseResult(au7, "NOT_RUN", "AU-7")), matrix).status() == gateb.run.Eligibility.Status.PASS,
                "eligibility: AU-7 deferred case exempt via the matrix (owner-approved deferral)");
        var inv = gateb.run.Eligibility.status("F-T", "L16", List.of(new gateb.run.Eligibility.CaseResult("1", "PASS", ""),
                new gateb.run.Eligibility.CaseResult("2", "FAIL", ""), new gateb.run.Eligibility.CaseResult("3", "INVALID", "")), matrix);
        check(inv.status() == gateb.run.Eligibility.Status.INVALID && inv.openCases().size() == 2, "eligibility: INVALID dominates, all open cases attributed");
    }

    static final String EXTRAS_NONE = "FragmentSha256=none\nDropIns=\nLinks=\nRuntimeOverrides=none\n";

    /** D4-41 CP-03: exact-state support, content drift before restoration, and retryable partial restoration. */
    static void serviceFreezeExact() throws Exception {
        String base = "UnitFileState=enabled\nRestart=on-failure\nActiveState=active\nFragmentPath=/usr/local/lib/systemd/system/u.service\n"
                + "DropInPaths=/etc/systemd/system/u.service.d/a.conf\nFragmentStat=root:root:644\n";
        for (String st : List.of("enabled-runtime", "indirect", "generated", "alias", "linked", "bad")) {
            check(!ServiceConfig.parseSystemd("u.service", base.replace("UnitFileState=enabled", "UnitFileState=" + st)).ok(),
                    "service config: UnitFileState " + st + " refused (not restorable exactly)");
        }
        for (String ac : List.of("failed", "activating", "deactivating", "reloading", "maintenance", "")) {
            check(!ServiceConfig.parseSystemd("u.service", base.replace("ActiveState=active", "ActiveState=" + ac)).ok(),
                    "service config: ActiveState '" + ac + "' refused (never treated as inactive)");
        }
        check(ServiceConfig.parseSystemd("u.service", base.replace("ActiveState=active", "ActiveState=failed"), false).ok(),
                "service config: an observation during maintenance records a failed state (only the snapshot is strict)");
        check(!ServiceConfig.parseSystemd("u.service", base + "RuntimeOverrides=/run/systemd/system/u.service.d \n").ok(),
                "service config: runtime override refused");
        ServiceConfig a = ServiceConfig.parseSystemd("u.service", base + "FragmentSha256=aa\nDropIns=/x@11 \nLinks=/etc/systemd/system/multi-user.target.wants/u.service \nRuntimeOverrides=none\n").config();
        ServiceConfig linksLost = ServiceConfig.parseSystemd("u.service", base + "FragmentSha256=aa\nDropIns=/x@11 \nLinks=\nRuntimeOverrides=none\n").config();
        ServiceConfig dropChanged = ServiceConfig.parseSystemd("u.service", base + "FragmentSha256=aa\nDropIns=/x@22 \nLinks=/etc/systemd/system/multi-user.target.wants/u.service \nRuntimeOverrides=none\n").config();
        check(a.differenceFrom(linksLost).isPresent(), "service config: a lost enablement link is a difference");
        check(a.differenceFrom(dropChanged).isPresent(), "service config: changed drop-in content is a difference");
        // drift during maintenance: nothing is re-applied
        Path dir = Files.createTempDirectory("gateb-selfcheck-drift");
        java.util.Map<String, String> unit = new java.util.HashMap<>(java.util.Map.of("UnitFileState", "enabled", "drop", "11"));
        List<String> applied = new ArrayList<>();
        ServiceFreeze.Shell shell = (allowFailure, cmd) -> {
            if (cmd.get(0).equals("systemctl") && cmd.get(1).equals("show")) {
                return "UnitFileState=" + unit.get("UnitFileState") + "\nRestart=on-failure\nActiveState=inactive\n"
                        + "FragmentPath=/usr/local/lib/systemd/system/u.service\nDropInPaths=/etc/systemd/system/u.service.d/a.conf\n";
            }
            if (cmd.get(0).equals("sh") && cmd.get(2).equals(ServiceFreeze.DIRECT)) {
                return "DIR /etc/systemd/system/u.service.d/a.conf\n/usr/local/lib/systemd/system/u.service@aa\n"
                        + "/etc/systemd/system/u.service.d/a.conf@" + unit.get("drop") + "\n";
            }
            if (cmd.get(0).equals("sh")) {
                return "FragmentSha256=aa\nDropIns=/etc/systemd/system/u.service.d/a.conf@" + unit.get("drop") + " \nLinks=\nRuntimeOverrides=none\n";
            }
            if (cmd.get(0).equals("systemctl")) {
                applied.add(cmd.get(1));
                switch (cmd.get(1)) {
                    case "mask" -> unit.put("UnitFileState", "masked");
                    case "unmask", "disable" -> unit.put("UnitFileState", "disabled");
                    case "enable" -> {
                        if ("fail-enable".equals(unit.get("mode"))) {
                            throw new java.io.IOException("systemctl enable failed (simulated)");
                        }
                        unit.put("UnitFileState", "enabled");
                    }
                    default -> { }
                }
            }
            return "";
        };
        ServiceFreeze f = new ServiceFreeze(ServiceConfig.Platform.SYSTEMD, shell, dir);
        f.freeze(List.of("u.service"));
        unit.put("drop", "99"); // administrator edits the drop-in while maintenance holds the unit
        applied.clear();
        boolean driftRefused = false;
        try {
            f.unfreeze(List.of("u.service"));
        } catch (ServiceFreeze.RestorationFailedException e) {
            driftRefused = e.getMessage().contains("changed during maintenance");
        }
        check(driftRefused && applied.isEmpty() && "masked".equals(unit.get("UnitFileState")) && f.recorded().isPresent(),
                "service freeze: configuration drift during maintenance refuses restoration with nothing re-applied (still masked)");
        unit.put("drop", "11");
        unit.put("mode", "fail-enable");
        boolean partial = false;
        try {
            f.unfreeze(List.of("u.service"));
        } catch (java.io.IOException e) {
            partial = true;
        }
        check(partial && f.recorded().isPresent(), "service freeze: a failed restore command leaves the snapshot (retryable partial restoration)");
        unit.remove("mode");
        f.unfreeze(List.of("u.service"));
        check("enabled".equals(unit.get("UnitFileState")) && f.recorded().isEmpty(), "service freeze: re-running X-3 (d) completes a partial restoration exactly");
    }

    static void serviceFreeze() throws Exception {
        serviceFreezeExact();
        // sd-20261209-28: M-4 verification reads the reported state (failed is frozen when masked; activating is not)
        for (String[] c : new String[][] {{"masked", "failed", "frozen"}, {"masked", "inactive", "frozen"}, {"masked", "activating", "not"},
                {"enabled", "inactive", "not"}, {"disabled", "failed", "not"}}) {
            ServiceFreeze.Shell sh = (allowFailure, cmd) -> "UnitFileState=" + c[0] + "\nActiveState=" + c[1] + "\nRestart=on-failure\n";
            boolean frozen = new ServiceFreeze(ServiceConfig.Platform.SYSTEMD, sh, Path.of(".")).notFrozen("u.service").isEmpty();
            check(frozen == c[2].equals("frozen"), "service freeze: M-4 verification " + c[0] + "/" + c[1] + " -> " + c[2]);
        }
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
        // D4-40 FP-04: active state, fragment identity and pre-existing masks.
        ServiceConfig act = ServiceConfig.parseSystemd("u.service", "UnitFileState=enabled\nRestart=on-failure\nActiveState=active\n"
                + "FragmentPath=/usr/local/lib/systemd/system/u.service\nDropInPaths=/etc/systemd/system/u.service.d/a.conf\nFragmentStat=root:root:644\n").config();
        check(act.restoreCommands().equals(List.of(List.of("systemctl", "unmask", "u.service"), List.of("systemctl", "enable", "u.service"),
                List.of("systemctl", "start", "u.service"))), "service config: an enabled active unit is re-enabled and started (exact, not generic)");
        check(act.values().get("DropInPaths").contains("a.conf") && act.values().get("FragmentStat").equals("root:root:644"),
                "service config: drop-ins and unit-file owner/mode recorded");
        ServiceConfig stopped = ServiceConfig.parseSystemd("u.service", "UnitFileState=enabled\nRestart=on-failure\nActiveState=inactive\n"
                + "FragmentPath=/usr/local/lib/systemd/system/u.service\nDropInPaths=/etc/systemd/system/u.service.d/a.conf\nFragmentStat=root:root:644\n").config();
        check(act.differenceFrom(stopped).isPresent() && stopped.differenceFrom(act).isPresent(),
                "service config: an active/inactive mismatch after restoration is a difference");
        ServiceConfig premasked = ServiceConfig.parseSystemd("u.service", "UnitFileState=masked\nRestart=on-failure\nActiveState=inactive\n").config();
        check(premasked.restoreCommands().equals(List.of(List.of("systemctl", "unmask", "u.service"), List.of("systemctl", "mask", "u.service"))),
                "service config: a pre-existing mask is restored as a mask, never started");
        ServiceFreeze.Shell oldLayout = (allowFailure, cmd) -> cmd.get(0).equals("systemctl") && cmd.get(1).equals("show")
                ? "UnitFileState=enabled\nRestart=on-failure\nActiveState=active\nFragmentPath=/etc/systemd/system/u.service\n"
                : cmd.get(0).equals("sh") ? EXTRAS_NONE : "";
        Path oldDir = Files.createTempDirectory("gateb-selfcheck-oldlayout");
        boolean oldRefused = false;
        try {
            new ServiceFreeze(ServiceConfig.Platform.SYSTEMD, oldLayout, oldDir).freeze(List.of("u.service"));
        } catch (java.io.IOException e) {
            oldRefused = e.getMessage().contains("former layout");
        }
        check(oldRefused && !Files.exists(oldDir.resolve(ServiceFreeze.SNAPSHOT)),
                "service freeze: a unit in the former /etc layout is refused before any change (no snapshot written)");

        // A fake service manager: freeze changes state; restore puts back whatever the commands say.
        Path dir = Files.createTempDirectory("gateb-selfcheck-freeze");
        java.util.Map<String, String> unit = new java.util.HashMap<>(java.util.Map.of("UnitFileState", "disabled"));
        boolean[] sabotage = {false};
        ServiceFreeze.Shell shell = (allowFailure, cmd) -> {
            if (cmd.get(0).equals("systemctl") && cmd.get(1).equals("show")) {
                return "UnitFileState=" + unit.get("UnitFileState") + "\nRestart=on-failure\nActiveState=inactive\n";
            }
            if (cmd.get(0).equals("sh")) {
                return cmd.get(2).equals(ServiceFreeze.DIRECT) ? "" : EXTRAS_NONE;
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

    /** A synthetic host for the adopted OS-native identity (D4-40 FP-02): every observation path without touching processes. */
    static final class FakeHost implements gateb.identity.OsProcessIdentity.Host {
        boolean windows;
        long own = 777;
        Map<String, String> links = new java.util.HashMap<>();
        Map<String, Object> files = new java.util.HashMap<>(); // String content or an IOException to throw
        gateb.identity.OsProcessIdentity.EntryState entry = gateb.identity.OsProcessIdentity.EntryState.NO_ENTRY;
        java.util.Deque<gateb.identity.OsProcessIdentity.WinAnswer> win = new java.util.ArrayDeque<>();

        @Override
        public boolean windows() {
            return windows;
        }

        @Override
        public long ownPid() {
            return own;
        }

        @Override
        public Optional<String> readLink(String path) {
            return Optional.ofNullable(links.get(path));
        }

        Map<String, java.util.Deque<Object>> seq = new java.util.HashMap<>(); // successive answers, then files
        Map<String, Long> devices = new java.util.HashMap<>();

        @Override
        public String readText(String path) throws java.io.IOException {
            java.util.Deque<Object> q = seq.get(path);
            Object v = q != null && !q.isEmpty() ? q.poll() : files.get(path);
            if (v instanceof java.io.IOException e) {
                throw e;
            }
            if (v == null) {
                throw new java.nio.file.NoSuchFileException(path);
            }
            return (String) v;
        }

        @Override
        public gateb.identity.OsProcessIdentity.EntryState procEntry(long pid) {
            return entry;
        }

        @Override
        public java.util.OptionalLong device(String path) {
            Long d = devices.containsKey(path) ? devices.get(path) : path.startsWith("/proc") ? PROC_DEV : null;
            return d == null || d < 0 ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(d);
        }

        @Override
        public gateb.identity.OsProcessIdentity.WinAnswer windowsQuery(long pid) {
            return win.isEmpty() ? new gateb.identity.OsProcessIdentity.WinFailed("no synthetic answer") : win.poll();
        }
    }

    static final String BOOT = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0";
    static final String STAT = "4242 (java (gas) x) S 1 4242 4242 0 -1 4194560 100 0 0 0 5 6 0 0 20 0 30 0 987654 123456 789 18446744073709551615";
    static final String MOUNTS = "22 25 0:21 / /proc rw,nosuid,nodev,noexec,relatime shared:12 - proc proc rw\n"
            + "40 22 0:35 / /proc/sys/fs/binfmt_misc rw,relatime shared:21 - autofs systemd-1 rw\n"
            + "25 1 8:1 / / rw,relatime shared:1 - ext4 /dev/sda1 rw\n";

    static final long PROC_DEV = gateb.identity.OsProcessIdentity.makedev(0, 21);
    static final String MACHINE = "0123456789abcdef0123456789abcdef";

    static FakeHost trustedLinux() {
        FakeHost h = new FakeHost();
        h.links.put("/proc/777/ns/pid", gateb.identity.OsProcessIdentity.INITIAL_PID_NAMESPACE);
        h.links.put("/proc/self", "777");
        h.files.put("/proc/777/status", "Name:\tjava\nNSpid:\t777\nPid:\t777\n");
        h.files.put("/proc/777/mountinfo", MOUNTS);
        h.files.put("/proc/sys/kernel/random/boot_id", BOOT + "\n");
        h.files.put("/etc/machine-id", MACHINE + "\n");
        h.files.put("/proc/4242/stat", STAT);
        return h;
    }

    static Classification cls(FakeHost h, String rec) {
        return gateb.identity.OsProcessIdentity.classify(h, rec).classification();
    }

    static void adoptedIdentity() {
        String rec = "gas-pid/1;linux;boot=" + BOOT + ";pid=4242;ticks=987654";
        // representation
        check(gateb.identity.ProcessIdentityToken.parse(rec) instanceof gateb.identity.ProcessIdentityToken.Valid, "token: canonical linux parses");
        check(gateb.identity.ProcessIdentityToken.parse("gas-pid/1;windows;pid=4242;created=134411015401991314")
                instanceof gateb.identity.ProcessIdentityToken.Valid, "token: canonical windows parses");
        check(gateb.identity.ProcessIdentityToken.parse(null) instanceof gateb.identity.ProcessIdentityToken.Legacy, "token: null is legacy");
        check(gateb.identity.ProcessIdentityToken.parse(rec.replace("gas-pid/1", "gas-pid/2")) instanceof gateb.identity.ProcessIdentityToken.Unsupported,
                "token: version 2 unsupported");
        check(gateb.identity.ProcessIdentityToken.parse(rec.replace(";pid=", ";pid=0")) instanceof gateb.identity.ProcessIdentityToken.Malformed,
                "token: leading zero malformed");
        check(gateb.identity.ProcessIdentityToken.parse(rec.replace(BOOT, BOOT.toUpperCase())) instanceof gateb.identity.ProcessIdentityToken.Malformed,
                "token: uppercase boot malformed");
        check(gateb.identity.ProcessIdentityToken.parse(rec + " ") instanceof gateb.identity.ProcessIdentityToken.Malformed, "token: trailing space malformed");
        check(gateb.identity.ProcessIdentityToken.parse("gas-pid/1;solaris;pid=1") instanceof gateb.identity.ProcessIdentityToken.Unsupported,
                "token: other platform tag unsupported");
        check(gateb.identity.ProcessIdentityToken.parse("2026-12-07T00:00:00Z") instanceof gateb.identity.ProcessIdentityToken.Malformed,
                "token: a legacy timestamp is never read as an identity");
        check(gateb.identity.ProcessIdentityToken.parse("gas-pid/1;linux;boot=" + BOOT + ";pid=4242;ticks=99999999999999999999")
                instanceof gateb.identity.ProcessIdentityToken.Malformed, "token: out-of-range ticks malformed");
        // Linux: trusted context
        check(cls(trustedLinux(), rec) == Classification.SAME, "linux: same boot, pid, ticks -> SAME (command with spaces and ')')");
        check(cls(trustedLinux(), rec.replace("ticks=987654", "ticks=987655")) == Classification.DIFFERENT, "linux: other ticks -> DIFFERENT");
        FakeHost gone = trustedLinux();
        gone.files.remove("/proc/4242/stat");
        check(cls(gone, rec) == Classification.ABSENT, "linux: ENOENT for stat and for /proc/<pid> -> ABSENT");
        FakeHost exists = trustedLinux();
        exists.files.put("/proc/4242/stat", new java.io.IOException("No such process"));
        exists.entry = gateb.identity.OsProcessIdentity.EntryState.PRESENT;
        check(cls(exists, rec) == Classification.REFUSE, "linux: read error while the entry exists -> REFUSE");
        FakeHost err = trustedLinux();
        err.files.put("/proc/4242/stat", new java.io.IOException("EIO"));
        err.entry = gateb.identity.OsProcessIdentity.EntryState.ERROR;
        check(cls(err, rec) == Classification.REFUSE, "linux: generic I/O error and an unexaminable entry -> REFUSE (never absence)");
        FakeHost ended = trustedLinux();
        ended.files.put("/proc/4242/stat", new java.io.IOException("No such process"));
        ended.entry = gateb.identity.OsProcessIdentity.EntryState.NO_ENTRY;
        check(cls(ended, rec) == Classification.ABSENT, "linux: ended during the read and its entry now ENOENT -> ABSENT");
        FakeHost denied = trustedLinux();
        denied.files.put("/proc/4242/stat", new java.nio.file.AccessDeniedException("/proc/4242/stat"));
        check(cls(denied, rec) == Classification.REFUSE, "linux: access denied -> REFUSE");
        FakeHost reboot = trustedLinux();
        reboot.files.put("/proc/sys/kernel/random/boot_id", "11111111-2222-3333-4444-555555555555\n");
        check(cls(reboot, rec) == Classification.ABSENT, "linux: recorded boot ended -> ABSENT");
        // Linux: untrusted context, each with the stat entry absent (the unsafe reading would be ABSENT)
        String[][] contexts = {
            {"ns", "pid:[4026532999]"}, {"ns", null}, {"self", "1"}, {"self", null},
            {"status", "Name:\tjava\nNSpid:\t777\t1\n"}, {"status", "Name:\tjava\n"},
            {"mountinfo", MOUNTS.replace(" - proc proc rw", " - proc proc rw,hidepid=2")},
            {"mountinfo", MOUNTS.replace(" - proc proc rw", " - proc proc rw,hidepid=invisible")},
            {"mountinfo", MOUNTS.replace("relatime shared:12", "relatime,subset=pid shared:12")},
            {"mountinfo", MOUNTS + "50 22 0:40 / /proc/4242 rw,relatime - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "51 22 0:41 / /proc/self rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "52 22 0:42 / /proc/sys/kernel rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "53 22 0:43 / /proc rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS.replace("22 25 0:21 / /proc", "22 25 0:21 /sub /proc")},
            {"mountinfo", "garbage line\n"}, {"mountinfo", MOUNTS.replace(" /proc rw", " /prox rw")},
            // D4-41 CP-01: ancestor overmounts of relevant paths, ambiguous stacked or misparented /proc, overmounted root
            {"mountinfo", MOUNTS + "54 22 0:44 / /proc/sys rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "55 22 0:45 / /proc/sys/kernel/random rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "56 22 0:46 / /proc/sys/kernel/random/boot_id rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "57 22 0:47 / /proc/777/ns rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "58 22 0:48 / /proc/thread-self rw - tmpfs tmpfs rw\n"},
            {"mountinfo", MOUNTS + "59 53 0:21 / /proc rw - proc proc rw\n53 1 0:43 / /proc rw - proc proc rw\n"},
            {"mountinfo", MOUNTS.replace("22 25 0:21 / /proc", "22 30 0:21 / /proc") + "30 25 8:2 / /mnt rw - ext4 /dev/sda2 rw\n"},
            {"mountinfo", MOUNTS.replace("22 25 0:21 / /proc", "22 99 0:21 / /proc")},
            {"mountinfo", MOUNTS + "61 25 8:3 / / rw - ext4 /dev/sda3 rw\n"},
            {"mountinfo", MOUNTS.replace("22 25 0:21", "22 25 x:21")},
            {"status", "Name:\tjava\nNSpid:\t777\nNSpid:\t777\n"},
            {"boot", "not-a-uuid\n"}};
        for (String[] c : contexts) {
            FakeHost h = trustedLinux();
            h.files.remove("/proc/4242/stat");
            switch (c[0]) {
                case "ns" -> { if (c[1] == null) { h.links.remove("/proc/777/ns/pid"); } else { h.links.put("/proc/777/ns/pid", c[1]); } }
                case "self" -> { if (c[1] == null) { h.links.remove("/proc/self"); } else { h.links.put("/proc/self", c[1]); } }
                case "status" -> h.files.put("/proc/777/status", c[1]);
                case "mountinfo" -> h.files.put("/proc/777/mountinfo", c[1]);
                default -> h.files.put("/proc/sys/kernel/random/boot_id", c[1]);
            }
            check(cls(h, rec) == Classification.REFUSE, "linux: untrusted context " + c[0] + " " + String.valueOf(c[1]).replace('\n', '|') + " -> REFUSE");
        }
        FakeHost unreadableMounts = trustedLinux();
        unreadableMounts.files.put("/proc/777/mountinfo", new java.io.IOException("EACCES"));
        check(cls(unreadableMounts, rec) == Classification.REFUSE, "linux: mountinfo unreadable -> REFUSE");
        linuxContextControls(rec);
        for (String bad : new String[] {"4242 (java) S 1 2", "4243 (java) S 1 4242 4242 0 -1 4194560 100 0 0 0 5 6 0 0 20 0 30 0 987654 1",
                STAT.replace(" 987654 ", " 98x654 "), STAT.replace(" 987654 ", " -1 "), "", "no parentheses"}) {
            FakeHost h = trustedLinux();
            h.files.put("/proc/4242/stat", bad);
            check(cls(h, rec) == Classification.REFUSE, "linux: malformed stat '" + bad + "' -> REFUSE");
        }
        check(cls(trustedLinux(), null) == Classification.REFUSE, "linux: legacy token -> REFUSE");
        check(cls(trustedLinux(), "gas-pid/1;windows;pid=4242;created=1") == Classification.REFUSE, "linux: windows token -> REFUSE");
        var self = gateb.identity.OsProcessIdentity.self(withOwn(trustedLinux(), 4242));
        check(self instanceof gateb.identity.OsProcessIdentity.Present p && p.identity().canonical().equals(rec), "linux: self identity canonical");
        // Windows
        String wrec = "gas-pid/1;windows;pid=4242;created=134411015401991314";
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinOpened.consistent(134411015401991314L, "STILL_ACTIVE")) == Classification.SAME,
                "windows: opened, same creation, active -> SAME");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinOpened.consistent(134411015401991314L, "259")) == Classification.SAME,
                "windows: exit code 259 (= STILL_ACTIVE) is never read as an exit -> SAME");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinOpened.consistent(134411015401991314L, "0")) == Classification.ABSENT,
                "windows: opened, same creation, exited (object referenced) -> ABSENT");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinOpened.consistent(134411015401991314L, "UNKNOWN")) == Classification.REFUSE,
                "windows: exit state unreadable -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinOpened.consistent(134411015401991315L, "STILL_ACTIVE")) == Classification.DIFFERENT,
                "windows: opened, other creation -> DIFFERENT");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "complete", false)) == Classification.ABSENT,
                "windows: INVALID_PARAMETER and absent from a complete list -> ABSENT");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "complete", true)) == Classification.REFUSE,
                "windows: INVALID_PARAMETER but listed (disagreement) -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "incomplete", null)) == Classification.REFUSE,
                "windows: incomplete enumeration -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "failed", null)) == Classification.REFUSE,
                "windows: failed enumeration -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(5, "complete", false)) == Classification.REFUSE,
                "windows: access denied, even if unlisted -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(5, "complete", true)) == Classification.REFUSE,
                "windows: access denied and listed -> REFUSE");
        check(clsWin(wrec, gateb.identity.OsProcessIdentity.WinNotOpened.both(31, "complete", false)) == Classification.REFUSE,
                "windows: other OpenProcess error -> REFUSE");
        check(clsWin(wrec, new gateb.identity.OsProcessIdentity.WinFailed("no answer within the 20000 ms deadline")) == Classification.REFUSE,
                "windows: deadline missed -> REFUSE");
        check(clsWin(null, gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "complete", false)) == Classification.REFUSE,
                "windows: legacy token -> REFUSE even when the pid is absent");
        check(clsWin("gas-pid/1;linux;boot=" + BOOT + ";pid=4242;ticks=1", gateb.identity.OsProcessIdentity.WinNotOpened.both(87, "complete", false))
                == Classification.REFUSE, "windows: linux token -> REFUSE");
        windowsAbsenceControls(wrec);
    }

    /** D4-41 CP-01: path binding, before/after context and ended-boot controls (each would otherwise permit a reclaim). */
    static void linuxContextControls(String rec) {
        String other = rec.replace("ticks=987654", "ticks=987655");
        check(cls(trustedLinux(), "gas-pid/1;linux;boot=11111111-2222-3333-4444-555555555555;pid=4242;ticks=987654")
                == Classification.ABSENT, "linux: recorded boot ended, machine identity established -> ABSENT");
        String oldBoot = "gas-pid/1;linux;boot=11111111-2222-3333-4444-555555555555;pid=4242;ticks=987654";
        String[] misbound = {"/proc/4242/stat", "/proc/4242", "/proc/sys/kernel/random/boot_id", "/proc/777/status",
            "/proc/777/mountinfo", "/proc/777", "/proc/777/ns", "/proc"};
        for (String path : misbound) {
            FakeHost h = trustedLinux();
            h.devices.put(path, PROC_DEV + 1);
            check(cls(h, other) == Classification.REFUSE, "linux: misbound " + path + " (other device), would-be DIFFERENT -> REFUSE");
            FakeHost u = trustedLinux();
            u.devices.put(path, -1L);
            check(cls(u, other) == Classification.REFUSE, "linux: device of " + path + " unknown, would-be DIFFERENT -> REFUSE");
        }
        FakeHost mb = trustedLinux();
        mb.files.remove("/proc/4242/stat");
        mb.devices.put("/proc/sys/kernel/random/boot_id", PROC_DEV + 7);
        check(cls(mb, rec) == Classification.REFUSE, "linux: misbound boot identity path, would-be ABSENT -> REFUSE");
        FakeHost mbBoot = trustedLinux();
        mbBoot.devices.put("/proc/sys/kernel/random/boot_id", PROC_DEV + 7);
        check(cls(mbBoot, oldBoot) == Classification.REFUSE, "linux: misbound boot identity path, would-be ended boot -> REFUSE");
        // context changes between the before and after observations
        String changedMounts = MOUNTS.replace("22 25 0:21 / /proc", "23 25 0:21 / /proc").replace("40 22 ", "40 23 ");
        String[][] after = {
            {"/proc/777/mountinfo", changedMounts, "mount id changed"},
            {"/proc/777/mountinfo", MOUNTS.replace(" - proc proc rw", " - proc proc rw,hidepid=2"), "hidepid appeared"},
            {"/proc/sys/kernel/random/boot_id", "22222222-2222-3333-4444-555555555555\n", "boot changed"},
            {"/etc/machine-id", "fedcba9876543210fedcba9876543210\n", "machine identity changed"}};
        for (String[] a : after) {
            for (String[] variant : new String[][] {{"DIFFERENT", other}, {"ABSENT", rec}, {"ended boot", oldBoot}}) {
                FakeHost h = trustedLinux();
                if (variant[0].equals("ABSENT")) {
                    h.files.remove("/proc/4242/stat");
                }
                Object first = h.files.get(a[0]);
                h.seq.put(a[0], new java.util.ArrayDeque<>(List.of(first)));
                h.files.put(a[0], a[1]);
                check(cls(h, variant[1]) == Classification.REFUSE, "linux: context " + a[2] + " after a would-be " + variant[0] + " -> REFUSE");
            }
        }
        FakeHost noMachine = trustedLinux();
        noMachine.files.remove("/etc/machine-id");
        check(cls(noMachine, oldBoot) == Classification.REFUSE, "linux: ended boot without an established machine identity -> REFUSE");
        FakeHost badMachine = trustedLinux();
        badMachine.files.put("/etc/machine-id", "not-hex\n");
        check(cls(badMachine, oldBoot) == Classification.REFUSE, "linux: ended boot with a malformed machine identity -> REFUSE");
        FakeHost untrustedOld = trustedLinux();
        untrustedOld.files.put("/proc/777/mountinfo", MOUNTS.replace(" - proc proc rw", " - proc proc rw,hidepid=2"));
        check(cls(untrustedOld, oldBoot) == Classification.REFUSE, "linux: ended boot under an untrusted context -> REFUSE");
        FakeHost untrustedDiff = trustedLinux();
        untrustedDiff.links.put("/proc/777/ns/pid", "pid:[4026532999]");
        check(cls(untrustedDiff, other) == Classification.REFUSE, "linux: different identity under an untrusted context -> REFUSE");
        FakeHost noBoot = trustedLinux();
        noBoot.files.remove("/proc/sys/kernel/random/boot_id");
        check(cls(noBoot, other) == Classification.REFUSE, "linux: boot identity missing -> REFUSE");
        FakeHost noStatus = trustedLinux();
        noStatus.files.remove("/proc/777/status");
        check(cls(noStatus, other) == Classification.REFUSE, "linux: own status missing -> REFUSE");
        check(gateb.identity.OsProcessIdentity.unescape("/a\\040b\\134c").equals("/a b\\c"), "linux: mountinfo octal escapes decoded");
        check(gateb.identity.OsProcessIdentity.makedev(259, 1) == ((259L & 0xfffL) << 8 | 1), "linux: makedev encoding");
    }

    static FakeHost withOwn(FakeHost h, long own) {
        h.own = own;
        h.links.put("/proc/self", Long.toString(own));
        h.links.put("/proc/" + own + "/ns/pid", h.links.remove("/proc/777/ns/pid"));
        h.files.put("/proc/" + own + "/status", "NSpid:\t" + own + "\n");
        h.files.put("/proc/" + own + "/mountinfo", h.files.remove("/proc/777/mountinfo"));
        return h;
    }

    /** D4-41 CP-01: enumeration-primary absence, corroboration, same-handle termination, parsing and executable context. */
    static void windowsAbsenceControls(String wrec) {
        var sys = new gateb.identity.OsProcessIdentity.WinEnum("complete", false, "system");
        var partial = new gateb.identity.OsProcessIdentity.WinEnum("complete", false, "partial");
        var listed = new gateb.identity.OsProcessIdentity.WinEnum("complete", true, "system");
        var incomplete = new gateb.identity.OsProcessIdentity.WinEnum("incomplete", null, "unknown");
        Object[][] notOpened = {
            {87, 87, sys, sys, Classification.ABSENT, "both complete system-wide lists omit, INVALID_PARAMETER twice"},
            {87, 87, partial, sys, Classification.REFUSE, "first list scope not system-wide"},
            {87, 87, sys, partial, Classification.REFUSE, "second list scope not system-wide"},
            {87, 87, sys, listed, Classification.REFUSE, "second list names the PID (disagreement)"},
            {87, 87, listed, sys, Classification.REFUSE, "first list names the PID (disagreement)"},
            {87, 87, sys, incomplete, Classification.REFUSE, "second list incomplete"},
            {87, 5, sys, sys, Classification.REFUSE, "second open access denied (contradiction)"},
            {87, 0, sys, sys, Classification.REFUSE, "second open succeeded (contradiction)"},
            {5, 5, sys, sys, Classification.REFUSE, "access denied though unlisted"},
            {31, 31, sys, sys, Classification.REFUSE, "lists omit but OpenProcess error is not INVALID_PARAMETER"}};
        for (Object[] c : notOpened) {
            var a = new gateb.identity.OsProcessIdentity.WinNotOpened((Integer) c[0], (Integer) c[1],
                    (gateb.identity.OsProcessIdentity.WinEnum) c[2], (gateb.identity.OsProcessIdentity.WinEnum) c[3]);
            check(clsWin(wrec, a) == c[4], "windows: " + c[5] + " -> " + c[4]);
        }
        long created = 134411015401991314L;
        Object[][] opened = {
            {"STILL_ACTIVE", "signaled", Classification.ABSENT, "signaled handle (terminated object; exit code 259) -> ABSENT"},
            {"0", "signaled", Classification.ABSENT, "signaled handle, retained object -> ABSENT"},
            {"0", "unsignaled", Classification.REFUSE, "unsignaled but an exit code (contradiction) -> REFUSE"},
            {"UNKNOWN", "unsignaled", Classification.REFUSE, "unsignaled, exit unreadable -> REFUSE"},
            {"0", "unavailable", Classification.SAME, "no SYNCHRONIZE: termination never inferred from the exit code -> SAME (no reclaim)"},
            {"STILL_ACTIVE", "unavailable", Classification.SAME, "no SYNCHRONIZE, active -> SAME"},
            {"0", "error", Classification.REFUSE, "wait failed -> REFUSE"}};
        for (Object[] c : opened) {
            check(clsWin(wrec, new gateb.identity.OsProcessIdentity.WinOpened(created, (String) c[0], (String) c[1])) == c[2],
                    "windows: " + c[3]);
        }
        check(clsWin(wrec, new gateb.identity.OsProcessIdentity.WinOpened(created + 1, "0", "signaled")) == Classification.DIFFERENT,
                "windows: other creation time on the opened object (PID reuse) -> DIFFERENT");
        String good = "GASPID NOTOPENED err=87 err2=87 enum=complete listed=false scope=system | enum=complete listed=false scope=system";
        check(gateb.identity.WindowsProcessQuery.parse(good) instanceof gateb.identity.OsProcessIdentity.WinNotOpened,
                "windows: helper answer parses");
        for (String bad : new String[] {"GASPID NOTOPENED err=87 enum=complete listed=false count=12",
                "GASPID OPENED created=1 exit=STILL_ACTIVE", good.replace(" | ", " "), good + " extra",
                "GASPID OPENED created=1 exit=0 signal=maybe", "GASPID BADREQUEST", ""}) {
            check(gateb.identity.WindowsProcessQuery.parse(bad) instanceof gateb.identity.OsProcessIdentity.WinFailed,
                    "windows: malformed or former-format answer '" + bad + "' -> no answer");
        }
        for (String[] ctx : new String[][] {{null, "C:\\Windows"}, {"C:\\Windows", null}, {"C:\\Windows", "D:\\Windows"},
                {"Windows", "Windows"}, {"\\\\server\\share", "\\\\server\\share"}, {"C:\\Windows\\..\\x", "C:\\Windows\\..\\x"},
                {"C:\\GatebNoSuchRoot", "C:\\GatebNoSuchRoot"}}) {
            check(gateb.identity.WindowsProcessQuery.powershell(ctx[0], ctx[1]) == null,
                    "windows: unsupported executable context SystemRoot=" + ctx[0] + " windir=" + ctx[1] + " -> not established");
        }
    }

    static Classification clsWin(String rec, gateb.identity.OsProcessIdentity.WinAnswer a) {
        FakeHost h = new FakeHost();
        h.windows = true;
        h.win.add(a);
        return cls(h, rec);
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
