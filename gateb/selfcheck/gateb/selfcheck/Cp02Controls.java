package gateb.selfcheck;

import gateb.guard.EvidenceSchedule;
import gateb.guard.PersistentGuard;
import gateb.identity.EvidenceMain;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import static gateb.selfcheck.SelfCheck.check;

/**
 * TEST-ONLY D4-44 CP-02 (D4-43-IR-02): SYNTHETIC, nonoperative controls of the expected-evidence schedule, recorder
 * admission, export population, retention receipt and cleanup eligibility. Manufactured schedules and evidence trees
 * only (temporary directories; a local synthetic git repository); no operative record, owner variable or VM. The
 * numbered labels are the D4-44 §25 controls.
 */
final class Cp02Controls {

    static final String GUEST = "GAS-GateB-Linux";
    static final String GUID = "11111111-2222-3333-4444-555555555555";
    static final String MEDIUM = "7".repeat(64);
    static final String MACHINE = "d".repeat(64);
    static final String VH = "gateb.identity.VmVhRecord";
    static final String ID = "gateb.identity.VmIdentityRecord";

    private Cp02Controls() {
    }

    static String schedule(String generation, String supersedes, String extra) {
        return String.join("\n", "schema=" + EvidenceSchedule.SCHEMA, "schedule=SC-01", "record=PV-01", "generation=" + generation,
                "execution_baseline=" + "a".repeat(40), "supersedes=" + supersedes, "retention_destination=G:\\GasRetention",
                "retention_receipt=owner-channel", "reconciled_cleanup_ledger=none", "guest=" + GUEST + "|" + GUID + "|" + MACHINE,
                "case=d8-reboot|D-8-identity|" + GUEST + "|" + ID + "|2|before-reboot:record+after-reboot:record|d8-identity.txt|raw+sanitized",
                "case=vh5-initial|V-H-5|" + GUEST + "|" + VH + "|3|initial:record|vh.txt|raw") + "\n" + extra;
    }

    static Map<String, String> record(byte[] schedule, String generation) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("record", "PV-01");
        r.put("generation", generation);
        r.put("implementation_commit", "a".repeat(40));
        r.put("guests", GUEST + ":ubuntu-24.04:2:4096:40:" + MACHINE);
        r.put("schedules", "D-8-identity,V-H-5");
        r.put("operations", "record,resume,export,cleanup");
        r.put("schedule_sha256", PersistentGuard.sha256(schedule));
        return r;
    }

    static byte[] b(String t) {
        return t.getBytes(StandardCharsets.UTF_8);
    }

    static EvidenceSchedule.Schedule parse(byte[] x) {
        return (EvidenceSchedule.Schedule) EvidenceSchedule.parse(x);
    }

    static byte[] admission(EvidenceSchedule.Schedule s, String rsha, String c, int n, String phase, String recorder, String gen, String resumes) {
        Map<String, String> a = new LinkedHashMap<>();
        a.put("SCHEDULE", s.id());
        a.put("SCHEDULE_SHA256", s.sha256());
        a.put("CASE", c);
        a.put("ATTEMPT", Integer.toString(n));
        a.put("PHASE", phase);
        a.put("OPERATION", "record");
        a.put("RESUMES", resumes);
        a.put("RECORDER", recorder);
        a.put("GUEST", GUEST);
        a.put("GUEST_MACHINE", MACHINE);
        a.put("AUTHORITY", "PV-01");
        a.put("GENERATION", gen);
        a.put("RECORD_SHA256", rsha);
        a.put("MEDIUM_DESCRIPTOR_SHA256", MEDIUM);
        a.put("BASELINE", "a".repeat(40));
        a.put("BUILD_SHA256", "1".repeat(64));
        a.put("SCRIPTS_SHA256", "2".repeat(64));
        a.put("JDK", "21.0.9+10-LTS");
        a.put("AT", "2026-12-10T00:00:00Z");
        return EvidenceSchedule.admissionText(a).getBytes(StandardCharsets.US_ASCII);
    }

    /** The complete manufactured population: d8-reboot COMPLETE at a1; vh5-initial FAILED at a1, COMPLETE at a2. */
    static Map<String, byte[]> tree(EvidenceSchedule.Schedule s, String rsha) {
        Map<String, byte[]> t = new TreeMap<>();
        String tok = " AUTHORITY=PV-01 GENERATION=3 RECORD_SHA256=" + rsha + " SCHEDULE_SHA256=" + s.sha256();
        t.put("d8-reboot/a1/ADMISSION-before-reboot.txt", admission(s, rsha, "d8-reboot", 1, "before-reboot", ID, "3", "none"));
        t.put("d8-reboot/a1/ADMISSION-after-reboot.txt", admission(s, rsha, "d8-reboot", 1, "after-reboot", ID, "3", "none"));
        t.put("d8-reboot/a1/d8-identity.txt", b("EVENT=before-reboot-authority" + tok + " CASE=d8-reboot ATTEMPT=1\nMACHINE VALID raw-id-1\n"));
        t.put("d8-reboot/a1/STATUS", b("STATUS=COMPLETE CASE=d8-reboot ATTEMPT=1 AT=2026-12-10T01:00:00Z\n"));
        t.put("d8-reboot/a1/diag/console.log", b("optional diagnostic\n"));
        t.put("vh5-initial/a1/ADMISSION-initial.txt", admission(s, rsha, "vh5-initial", 1, "initial", VH, "3", "none"));
        t.put("vh5-initial/a1/vh.txt", b("EVENT=initial-authority" + tok + " CASE=vh5-initial ATTEMPT=1\n"));
        t.put("vh5-initial/a1/STATUS", b("STATUS=FAILED CASE=vh5-initial ATTEMPT=1 AT=2026-12-10T02:00:00Z\n"));
        t.put("vh5-initial/a2/ADMISSION-initial.txt", admission(s, rsha, "vh5-initial", 2, "initial", VH, "3", "none"));
        t.put("vh5-initial/a2/vh.txt", b("EVENT=initial-authority" + tok + " CASE=vh5-initial ATTEMPT=2\n"));
        t.put("vh5-initial/a2/STATUS", b("STATUS=COMPLETE CASE=vh5-initial ATTEMPT=2 AT=2026-12-10T03:00:00Z\n"));
        return t;
    }

    static Map<String, byte[]> published() {
        Map<String, byte[]> p = new TreeMap<>();
        p.put("d8-reboot/a1/d8-identity.txt", b("EVENT=before-reboot-authority (sanitized)\nMACHINE VALID sha256:" + "9".repeat(64) + "\n"));
        return p;
    }

    static void run() throws Exception {
        String rsha = "8".repeat(64);
        byte[] sb = b(schedule("3", "none", ""));
        Map<String, String> rec = record(sb, "3");
        Object parsed = EvidenceSchedule.parse(sb);
        check(parsed instanceof EvidenceSchedule.Schedule && EvidenceSchedule.bindingProblem(sb, rec, null) == null,
                "CP-02 positive: an exact complete schedule parses canonically and binds to the admitted record (" + parsed + ")");
        if (!(parsed instanceof EvidenceSchedule.Schedule s)) {
            return;
        }
        BiConsumer<String, Object> refused = (label, why) -> check(why != null && !(why instanceof List<?> l && l.isEmpty()),
                "CP-02 " + label + " -> refused (" + why + ")");
        Set<String> attached = Set.of(MEDIUM);
        var good = EvidenceSchedule.population(s, rec, rsha, GUEST, attached, tree(s, rsha), published());
        check(good.problems().isEmpty() && good.cases().get("d8-reboot").startsWith("COMPLETE at a1")
                        && good.cases().get("vh5-initial").startsWith("COMPLETE at a2 (adverse attempts a1..a1 preserved)")
                        && "FAILED".equals(good.attempts().get("vh5-initial/a1")),
                "CP-02 positive: attributable recording population verifies (adverse a1 preserved, retry a2 COMPLETE): " + good);
        Function<Consumer<Map<String, byte[]>>, List<String>> mutate = m -> {
            Map<String, byte[]> t = tree(s, rsha);
            m.accept(t);
            return EvidenceSchedule.population(s, rec, rsha, GUEST, attached, t, published()).problems();
        };
        Path root = Path.of("..").toAbsolutePath().normalize();

        // 1, 2: the schedule itself
        refused.accept("1 missing authenticated schedule", EvidenceSchedule.bindingProblem(null, rec, null));
        refused.accept("2 schedule digest mismatch", EvidenceSchedule.bindingProblem(b(schedule("3", "none", "").replace("vh.txt", "vh-other.txt")), rec, null));
        refused.accept("2b pre-D4-44 record without schedule_sha256", EvidenceSchedule.bindingProblem(sb, Map.of("record", "PV-01", "generation", "3"), null));
        refused.accept("2c non-canonical serialization (CRLF)", EvidenceSchedule.parse(b(schedule("3", "none", "").replace("\n", "\r\n"))));
        refused.accept("2d non-canonical line order", EvidenceSchedule.parse(b(schedule("3", "none", "").replace(
                "case=d8-reboot", "case=zz-tmp").replace("case=vh5-initial", "case=d8-reboot").replace("case=zz-tmp", "case=vh5-initial"))));

        // 3: the export population is the schedule's; a caller-chosen member set neither replaces nor weakens it
        refused.accept("3 caller-substituted expected-member set", mutate.apply(t -> t.put("vh5-initial/a2/operator-chosen.txt",
                t.remove("vh5-initial/a2/vh.txt"))));
        String export = Files.readString(root.resolve("gateb/vm/06-ExportEvidence.ps1"));
        check(!export.contains("$ExpectedMember") && !export.contains("$RunLabel,") && export.contains("Invoke-GateBEvidenceMain @('export-verify'"),
                "CP-02 3b the export script takes no expected-member argument and verifies through EvidenceMain export-verify");

        // 4-8: recordings and attempts
        refused.accept("4 missing planned recording", mutate.apply(t -> t.keySet().removeIf(k -> k.startsWith("d8-reboot/"))));
        refused.accept("5 missing required attempt (a3 admitted after a never-admitted a2)", EvidenceSchedule.admissionProblem(s,
                new EvidenceSchedule.Recording("vh5-initial", 3, "initial", 0), "V-H-5", "record", GUEST, MACHINE, VH, Set.of(), null, null));
        refused.accept("6 omitted failed attempt (a1 removed, a2 kept)", mutate.apply(t -> t.keySet().removeIf(k -> k.startsWith("vh5-initial/a1/"))));
        refused.accept("6b omitted interrupted attempt (a2 removed, a3 resumes it)", mutate.apply(t -> {
            t.put("vh5-initial/a3/ADMISSION-initial.txt", admission(s, rsha, "vh5-initial", 3, "initial", VH, "3", "a2"));
            t.keySet().removeIf(k -> k.startsWith("vh5-initial/a2/"));
        }));
        refused.accept("7 duplicate attempt identity (phase admitted twice)", EvidenceSchedule.admissionProblem(s,
                new EvidenceSchedule.Recording("vh5-initial", 1, "initial", 0), "V-H-5", "record", GUEST, MACHINE, VH, Set.of("ADMISSION-initial.txt"), null, null));
        refused.accept("7b duplicate recording (a further attempt after a COMPLETE one)", mutate.apply(t -> {
            t.put("vh5-initial/a3/ADMISSION-initial.txt", admission(s, rsha, "vh5-initial", 3, "initial", VH, "3", "none"));
            t.put("vh5-initial/a3/STATUS", b("STATUS=FAILED CASE=vh5-initial ATTEMPT=3 AT=2026-12-10T04:00:00Z\n"));
        }));
        refused.accept("7c duplicate case identity in the schedule", EvidenceSchedule.parse(b(schedule("3", "none", "")
                + "case=vh5-initial|V-H-5|" + GUEST + "|" + VH + "|3|initial:record|vh.txt|raw\n")));
        refused.accept("8 unauthorized deferral (operator DEFERRED marker; recording missing)", mutate.apply(t -> {
            t.keySet().removeIf(k -> k.startsWith("d8-reboot/"));
            t.put("d8-reboot/a1/DEFERRED", b("deferred by operator\n"));
        }));
        refused.accept("8b unauthorized deferral (STATUS=DEFERRED)", mutate.apply(t -> t.put("vh5-initial/a2/STATUS",
                b("STATUS=DEFERRED CASE=vh5-initial ATTEMPT=2 AT=2026-12-10T03:00:00Z\n"))));

        // 9: an authorized deferral exists only in the authenticated schedule and is classified non-success
        byte[] db = b(schedule("3", "none", "deferral=d8-reboot|1|D4-99\n"));
        EvidenceSchedule.Schedule ds = parse(db);
        Map<String, byte[]> dt = tree(ds, rsha);
        dt.keySet().removeIf(k -> k.startsWith("d8-reboot/"));
        var dp = EvidenceSchedule.population(ds, record(db, "3"), rsha, GUEST, attached, dt, Map.of());
        check(dp.problems().isEmpty() && dp.cases().get("d8-reboot").startsWith(EvidenceSchedule.DEFERRED)
                        && dp.cases().get("d8-reboot").contains("NOT EXECUTION CREDIT"),
                "CP-02 9 authorized deferral accepted only from the authenticated schedule and classified non-success: " + dp.cases());
        refused.accept("9b a deferred case admits no recording", EvidenceSchedule.admissionProblem(ds,
                new EvidenceSchedule.Recording("d8-reboot", 1, "before-reboot", 0), "D-8-identity", "record", GUEST, MACHINE, ID, Set.of(), null, null));

        // 10-13, 16: recorder admission
        Function<String[], String> adm = v -> EvidenceSchedule.admissionProblem(s, (EvidenceSchedule.Recording) EvidenceSchedule.parseRecording(v[0]),
                v[1], v[2], v[3], v[4], v[5], v[6] == null ? Set.of() : Set.of(v[6].split(",")), v[7] == null ? null : Set.of(v[7].split(",")), v[8]);
        check(adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity", "record", GUEST, MACHINE, ID, null, null, null}) == null
                        && adm.apply(new String[] {"d8-reboot/a1/after-reboot", "D-8-identity", "record", GUEST, MACHINE, ID, "ADMISSION-before-reboot.txt", null, null}) == null
                        && adm.apply(new String[] {"vh5-initial/a2/initial+resumes=a1", "V-H-5", "record", GUEST, MACHINE, VH, null, "ADMISSION-initial.txt,vh.txt", null}) == null,
                "CP-02 positive: a scheduled first phase, its continuing phase and the resume of an interrupted attempt are admitted");
        refused.accept("10 wrong guest", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity", "record", "GAS-GateB-Windows", MACHINE, ID, null, null, null}));
        refused.accept("10b wrong enrolled machine", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity", "record", GUEST, "e".repeat(64), ID, null, null, null}));
        refused.accept("11 wrong operation", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity", "resume", GUEST, MACHINE, ID, null, null, null}));
        refused.accept("11b wrong schedule", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "V-H-5", "record", GUEST, MACHINE, ID, null, null, null}));
        refused.accept("12 wrong recorder", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity", "record", GUEST, MACHINE, VH, null, null, null}));
        refused.accept("12b wrong recorder in the exported admission", mutate.apply(t -> t.put("vh5-initial/a2/ADMISSION-initial.txt",
                admission(s, rsha, "vh5-initial", 2, "initial", "gateb.run.VhProbe", "3", "none"))));
        refused.accept("13 wrong authority generation (record generation 4, schedule 3)", EvidenceSchedule.bindingProblem(sb, record(sb, "4"), null));
        refused.accept("13b admission of another generation", mutate.apply(t -> t.put("vh5-initial/a2/ADMISSION-initial.txt",
                admission(s, rsha, "vh5-initial", 2, "initial", VH, "2", "none"))));
        refused.accept("14 mixed-generation evidence (a member records generation 2)", mutate.apply(t -> t.put("vh5-initial/a2/vh.txt",
                b("EVENT=initial-authority AUTHORITY=PV-01 GENERATION=2 RECORD_SHA256=" + rsha + "\n"))));
        List<String> ledger = List.of("2026-12-09T00:00:00Z ATTACHED vm=" + GUID + " guest=" + GUEST + " generation=2 record=PV-01 record_sha256=" + rsha
                + " descriptor_sha256=" + MEDIUM + " medium_sha256=" + "6".repeat(64));
        refused.accept("15 historical attachment not applicable (ATTACHED for generation 2 only)", EvidenceSchedule.population(s, rec, rsha, GUEST,
                EvidenceSchedule.applicableAttachments(ledger, GUID, "3", rsha), tree(s, rsha), published()).problems());
        check(EvidenceSchedule.applicableAttachments(List.of(ledger.get(0).replace("generation=2", "generation=3")), GUID, "3", rsha).equals(attached),
                "CP-02 positive: an ATTACHED entry for this VM, generation and record digest is applicable");
        refused.accept("16 incorrect resume identity (a3 resumes a1)", adm.apply(new String[] {"vh5-initial/a3/initial+resumes=a1", "V-H-5", "record",
                GUEST, MACHINE, VH, null, "ADMISSION-initial.txt", null}));
        refused.accept("16b resume of an attempt that ended (not interrupted)", adm.apply(new String[] {"vh5-initial/a2/initial+resumes=a1", "V-H-5",
                "record", GUEST, MACHINE, VH, null, "ADMISSION-initial.txt,STATUS", "FAILED"}));
        refused.accept("16c exported resume naming the wrong attempt", mutate.apply(t -> t.put("vh5-initial/a2/ADMISSION-initial.txt",
                admission(s, rsha, "vh5-initial", 2, "initial", VH, "3", "a5"))));

        // 17: amendments
        String oldSha = PersistentGuard.sha256(sb);
        String amendedText = schedule("4", "SC-01:" + oldSha, "").replace("schedule=SC-01", "schedule=SC-02")
                + "";
        amendedText = amendedText.replace("vh.txt|raw\n", "vh.txt|raw\ncase=vh5-repeat|V-H-5|" + GUEST + "|" + VH + "|1|initial:record|vh.txt|raw\n");
        byte[] amended = b(amendedText);
        check(EvidenceSchedule.bindingProblem(amended, record(amended, "4"), sb) == null,
                "CP-02 positive: a successor schedule under a new generation carrying every superseded case forward is admitted ("
                        + EvidenceSchedule.bindingProblem(amended, record(amended, "4"), sb) + ")");
        refused.accept("17 unauthorized schedule amendment (superseded schedule not preserved)", EvidenceSchedule.bindingProblem(amended, record(amended, "4"), null));
        byte[] dropped = b(amendedText.replaceAll("case=d8-reboot[^\n]*\n", ""));
        refused.accept("17b unauthorized schedule amendment (a superseded case dropped)", EvidenceSchedule.bindingProblem(dropped, record(dropped, "4"), sb));
        byte[] same = b(amendedText.replace("generation=4", "generation=3"));
        refused.accept("17c unauthorized schedule amendment (same generation)", EvidenceSchedule.bindingProblem(same, record(same, "3"), sb));

        // 18: members
        refused.accept("18 missing required raw member of a COMPLETE attempt", mutate.apply(t -> t.remove("d8-reboot/a1/d8-identity.txt")));
        refused.accept("18b missing required sanitized member", EvidenceSchedule.population(s, rec, rsha, GUEST, attached, tree(s, rsha), Map.of()).problems());
        Map<String, byte[]> rawPublished = new TreeMap<>(published());
        rawPublished.put("vh5-initial/a2/vh.txt", b("x\n"));
        refused.accept("18c raw-only case published", EvidenceSchedule.population(s, rec, rsha, GUEST, attached, tree(s, rsha), rawPublished).problems());
        refused.accept("18d unsanitized raw identifier published", EvidenceSchedule.population(s, rec, rsha, GUEST, attached, tree(s, rsha),
                Map.of("d8-reboot/a1/d8-identity.txt", b("MACHINE VALID raw-id-1\n"))).problems());

        Map<String, String> labels = Map.of(GUEST, "SC-01-Linux");
        Map<String, String> man = Map.of("SC-01-Linux", "4".repeat(64));
        Map<String, String> atts = new TreeMap<>(good.attempts());
        Path tmp = Files.createTempDirectory("gateb-cp02-");
        try {
            // 19: an export whose manifest re-verifies but that omits a required recording
            Path exp = tmp.resolve("Evidence").resolve("SC-01-Linux");
            Map<String, byte[]> partial = tree(s, rsha);
            partial.keySet().removeIf(k -> k.startsWith("vh5-initial/"));
            StringBuilder sums = new StringBuilder();
            for (var e : partial.entrySet()) {
                Path f = exp.resolve("exact").resolve(e.getKey());
                Files.createDirectories(f.getParent());
                Files.write(f, e.getValue());
                sums.append(PersistentGuard.sha256(e.getValue())).append("  exact\\").append(e.getKey().replace('/', '\\')).append("\n");
            }
            Files.writeString(exp.resolve("SHA256SUMS-exact.txt"), sums);
            List<String> tp = new ArrayList<>();
            var hashed = EvidenceSchedule.population(s, rec, rsha, GUEST, attached, EvidenceMain.readTree(exp.resolve("exact"), tp), published());
            check(EvidenceMain.manifestProblems(exp).isEmpty() && tp.isEmpty() && !hashed.problems().isEmpty(),
                    "CP-02 19 correctly hashed but incomplete export -> the manifest re-verifies yet the population is refused (" + hashed.problems() + ")");
            Files.writeString(exp.resolve("exact").resolve("d8-reboot").resolve("a1").resolve("STATUS"), "STATUS=FAILED CASE=d8-reboot ATTEMPT=1 AT=x\n");
            refused.accept("19b the manifest detects changed bytes", EvidenceMain.manifestProblems(exp));

            // 22, 23: a git-backed receipt against a real, local, synthetic repository
            Path repo = tmp.resolve("retention-repo");
            Files.createDirectories(repo.resolve("gateb").resolve("retention"));
            String init = EvidenceMain.git(repo, "init", "-q");
            EvidenceMain.git(repo, "config", "user.email", "selfcheck@invalid");
            EvidenceMain.git(repo, "config", "user.name", "selfcheck");
            EvidenceMain.git(repo, "config", "core.autocrlf", "false");
            EvidenceMain.git(repo, "config", "commit.gpgsign", "false");
            EvidenceMain.git(repo, "config", "remote.origin.url", "https://github.com/Owner/Retention.git");
            Files.writeString(repo.resolve("README.txt"), "synthetic\n");
            EvidenceMain.git(repo, "add", "README.txt");
            EvidenceMain.git(repo, "commit", "-q", "-m", "no receipt");
            String bare = EvidenceMain.git(repo, "rev-parse", "HEAD");
            EvidenceSchedule.Schedule gs = parse(b(schedule("3", "none", "").replace("retention_receipt=owner-channel", "retention_receipt=git:Owner/Retention")));
            byte[] grec = b(EvidenceSchedule.receiptText(gs, "Linux", man, atts));
            Files.write(repo.resolve(EvidenceSchedule.receiptName(gs, "Linux", true)), grec);
            EvidenceMain.git(repo, "add", "-A");
            EvidenceMain.git(repo, "commit", "-q", "-m", "receipt");
            String withReceipt = EvidenceMain.git(repo, "rev-parse", "HEAD");
            check(init != null && bare != null && withReceipt != null && !bare.equals(withReceipt), "CP-02 synthetic git repository created");
            String gsha = PersistentGuard.sha256(grec);
            Function<String, List<String>> gitCase = c -> EvidenceSchedule.retentionProblems(gs, "Linux", grec, gsha, labels, man, man, atts, List.of(), c,
                    EvidenceMain.observeGit(repo, c, EvidenceSchedule.receiptName(gs, "Linux", true)));
            check(withReceipt != null && gitCase.apply(withReceipt).isEmpty(), "CP-02 positive: a git-backed receipt verified in its commit object"
                    + (withReceipt == null ? "" : " " + gitCase.apply(withReceipt)));
            refused.accept("22 syntactically valid but nonexistent commit", gitCase.apply("0123456789abcdef0123456789abcdef01234567"));
            refused.accept("22b commit shape only (malformed)", gitCase.apply("not-a-commit"));
            refused.accept("23 existing commit lacking the retained receipt", bare == null ? null : gitCase.apply(bare));
            refused.accept("23b commit of another repository", EvidenceSchedule.retentionProblems(gs, "Linux", grec, gsha, labels, man, man, atts,
                    List.of(), withReceipt, new EvidenceSchedule.GitObservation("commit", "https://github.com/Other/Repo.git", grec)));
        } finally {
            try (var w = Files.walk(tmp)) {
                for (Path q : w.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    q.toFile().setWritable(true);
                    Files.deleteIfExists(q);
                }
            }
        }

        // 20, 21, 24-29: retention and cleanup (owner-channel model)
        refused.accept("20 unapproved retention destination (inside the workspace)", EvidenceSchedule.parse(b(schedule("3", "none", "")
                .replace("G:\\GasRetention", "F:\\GAS-GateB\\Retained"))));
        refused.accept("20b relative retention destination", EvidenceSchedule.parse(b(schedule("3", "none", "").replace("G:\\GasRetention", "Retained"))));
        String cleanup = Files.readString(root.resolve("gateb/vm/09-Cleanup.ps1"));
        check(!cleanup.contains("$ExternalCopyRoot") && !cleanup.contains("$RequiredExports") && !cleanup.contains("$ConfirmEvidencePreservedAtCommit")
                        && cleanup.contains("Invoke-GateBEvidenceMain (@('cleanup-verify'"),
                "CP-02 20c cleanup takes no caller destination or export list; it verifies through EvidenceMain cleanup-verify");
        byte[] receipt = b(EvidenceSchedule.receiptText(s, "Linux", man, atts));
        String approved = PersistentGuard.sha256(receipt);
        check(EvidenceSchedule.retentionProblems(s, "Linux", receipt, approved, labels, man, man, atts, List.of(), null, null).isEmpty(),
                "CP-02 positive: an owner-approved receipt over the verified export, its retained bytes and every attempt -> eligible");
        refused.accept("21 fabricated retention receipt (no owner digest)", EvidenceSchedule.retentionProblems(s, "Linux", receipt, null, labels, man, man,
                atts, List.of(), null, null));
        byte[] selfMade = b(new String(receipt, StandardCharsets.UTF_8) + "attempt=extra|COMPLETE\n");
        refused.accept("21b self-generated receipt with digests but without the owner's approval", EvidenceSchedule.retentionProblems(s, "Linux", selfMade,
                approved, labels, man, man, atts, List.of(), null, null));
        refused.accept("24 incorrect retained-byte digest", EvidenceSchedule.retentionProblems(s, "Linux", receipt, approved, labels, man,
                Map.of("SC-01-Linux", "5".repeat(64)), atts, List.of(), null, null));
        refused.accept("25 cleanup with an omitted required export", EvidenceSchedule.retentionProblems(s, "Linux", receipt, approved, labels, Map.of(),
                Map.of(), atts, List.of(), null, null));
        Map<String, String> noAdverse = new TreeMap<>(atts);
        noAdverse.remove("vh5-initial/a1");
        byte[] omits = b(EvidenceSchedule.receiptText(s, "Linux", man, noAdverse));
        refused.accept("26 cleanup with an omitted adverse attempt (an owner-approved receipt lacking vh5-initial/a1)", EvidenceSchedule.retentionProblems(
                s, "Linux", omits, PersistentGuard.sha256(omits), labels, man, man, atts, List.of(), null, null));
        refused.accept("27 empty evidence population (a schedule without a case)", EvidenceSchedule.parse(b(String.join("\n",
                List.of(schedule("3", "none", "").split("\n")).subList(0, 10)) + "\n")));
        refused.accept("27b empty evidence population for a guest", EvidenceSchedule.population(s, rec, rsha, "GAS-GateB-Windows", attached,
                Map.of(), Map.of()).problems());
        refused.accept("28 -OnlyVm attempted bypass (scope receipt, unresolved population of that guest)", EvidenceSchedule.retentionProblems(s, "Linux",
                receipt, approved, labels, man, man, atts, List.of("missing planned recording: case d8-reboot"), null, null));
        check(cleanup.contains("$scope = if ($OnlyVm)") && cleanup.contains("cleanup-verify"),
                "CP-02 28b -OnlyVm only narrows the scope passed to the same retention verification (it never skips it)");
        List<String> interrupted = List.of("t CLEANUP-STARTED targets=GAS-GateB-Linux", "t REMOVED-VM GAS-GateB-Linux vm=" + GUID);
        refused.accept("29 interrupted earlier cleanup", EvidenceSchedule.ledgerProblem(s, interrupted, "3".repeat(64)));
        check(EvidenceSchedule.ledgerProblem(s, List.of(interrupted.get(0), "t CLEANUP-COMPLETED targets=GAS-GateB-Linux"), "3".repeat(64)) == null,
                "CP-02 29b a repeated cleanup after a completed one is admitted (it removes only what is still present and accounted for)");
        EvidenceSchedule.Schedule rs = parse(b(schedule("3", "none", "").replace("reconciled_cleanup_ledger=none", "reconciled_cleanup_ledger=" + "3".repeat(64))));
        check(EvidenceSchedule.ledgerProblem(rs, interrupted, "3".repeat(64)) == null,
                "CP-02 29c an interrupted cleanup is admitted again only when a successor schedule names the reconciled ledger");

        // 30: direct recorder or alternate entry point
        refused.accept("30 alternate entry point as recorder (PersistentGuardMain)", adm.apply(new String[] {"d8-reboot/a1/before-reboot", "D-8-identity",
                "record", GUEST, MACHINE, "gateb.identity.PersistentGuardMain", null, null, null}));
        refused.accept("30b recorder started without a recording identity", EvidenceSchedule.parseRecording(null) instanceof String w ? w : null);
        List<String> unscheduled = new ArrayList<>();
        for (String t : List.of("gateb/src", "gateb/harness")) {
            try (var w = Files.walk(root.resolve(t))) {
                for (Path f : w.filter(x -> x.toString().endsWith(".java")).toList()) {
                    String src = Files.readString(f);
                    String cls = root.resolve(t).relativize(f).toString().replace('\\', '/').replaceAll("\\.java$", "").replace('/', '.');
                    if (src.matches("(?s).*PersistentRequests\\.admit\\([^;]*, false, null\\).*") && !EvidenceSchedule.RECORDERS.contains(cls)) {
                        unscheduled.add(cls);
                    }
                }
            }
        }
        check(unscheduled.isEmpty(), "CP-02 30c every guest-side admission is made by a scheduled recorder class (others: " + unscheduled + ")");
        String reqs = Files.readString(root.resolve("gateb/src/gateb/identity/PersistentRequests.java"));
        check(reqs.contains("openAttempt(v, rq, recorder(), evidenceMount(), System.getenv(RECORDING_ENV))"),
                "CP-02 30d the common admission boundary opens the scheduled attempt for every guest-side admission");
    }
}
