package gateb.selfcheck;

import gateb.guard.EvidenceSchedule;
import gateb.guard.OwnerDigestChannel;
import gateb.guard.PersistentGuard;
import gateb.identity.EvidenceMain;
import gateb.identity.PersistentGuardMain;
import gateb.identity.PersistentRequests;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static gateb.selfcheck.SelfCheck.check;

/**
 * TEST-ONLY D4-45 CP-06: production-composition controls B (provision), C (registration, recording, export) and D
 * (retention, plan, start) over a MANUFACTURED world in a temporary directory: a synthetic repository holding a
 * synthetic record (owner decision {@value #FIXTURE_DECISION}, never operative) and schedule, a manufactured guest
 * evidence mount, workspace, host ledgers and retention destination. The guard composition
 * ({@link PersistentGuard#evaluate(Path, PersistentGuard.Request, OwnerDigestChannel.Reading)}), recorder admission
 * ({@link PersistentRequests#openAttempt}), the guard output formatter and every {@link EvidenceMain} verb run
 * unchanged; only the external effects are replaced: the owner digest channels, the request's observed host identity
 * and the physical destination location and volume identity. NOT GATE B EVIDENCE; no VM, owner variable or credential.
 * <p>
 * {@link #main} serves the PowerShell controls (gateb/vm-controls/CP45-ProductionControls.ps1) with the same world: it
 * refuses unless the world lies under the temporary directory and its record carries the fixture decision.
 */
public final class Cp45Controls {

    static final String FIXTURE_DECISION = "D4-999";
    static final String LINUX = "GAS-GateB-Linux";
    static final String GUID = "11111111-2222-3333-4444-555555555555";
    static final String SYSTEM_DISK = "aaaaaaaa-0000-0000-0000-000000000001";
    static final String EVIDENCE_DISK = "aaaaaaaa-0000-0000-0000-000000000002";
    static final String COMMIT = "a".repeat(40);
    static final String PROC = "b".repeat(64);
    static final String HOST = "c".repeat(64);
    static final String MACHINE = "d".repeat(64);
    static final String BUILD = "1".repeat(64);
    static final String SCRIPTS = "2".repeat(64);
    static final String SOURCES = "3".repeat(64);
    static final String JDK = "21.0.9+10-LTS";
    static final String ID = "gateb.identity.VmIdentityRecord";
    static final String VH = "gateb.identity.VmVhRecord";
    static final String DEST = "G:\\GasRetention";

    private Cp45Controls() {
    }

    // ---- the manufactured world -------------------------------------------------------------------------------------

    /** A manufactured world. {@code variant}: record (default), provision, git, deferral, supersede. */
    static final class World {
        final Path dir;
        final Path repo;
        final Path ws;
        final Path mount;
        final Path dest;
        final String variant;
        byte[] record;
        byte[] schedule;
        String retentionApproval;
        Instant now = Instant.now();
        int minimumGeneration;
        String build = BUILD;

        World(Path dir, String variant) throws IOException {
            this.dir = dir;
            this.variant = variant;
            this.repo = Files.createDirectories(dir.resolve("repo"));
            this.ws = Files.createDirectories(dir.resolve("ws"));
            this.mount = Files.createDirectories(dir.resolve("mount"));
            this.dest = Files.createDirectories(dir.resolve("dest")).toRealPath();
            Files.createDirectories(repo.resolve("gateb"));
            Path rf = repo.resolve(PersistentGuard.RECORD);
            Path sf = repo.resolve(EvidenceSchedule.FILE);
            if (Files.exists(rf)) {
                record = Files.readAllBytes(rf);
                schedule = Files.exists(sf) ? Files.readAllBytes(sf) : null;
                Path ap = dir.resolve("retention-approval.txt");
                retentionApproval = Files.exists(ap) ? Files.readString(ap).strip() : null;
                return;
            }
            boolean prov = variant.equals("provision");
            String media = "ubuntu.iso:" + PersistentGuard.sha256("synthetic iso\n".getBytes(StandardCharsets.UTF_8));
            if (!prov) {
                String sched = String.join("\n", "schema=" + EvidenceSchedule.SCHEMA, "schedule=SC-01", "record=PV-01", "generation=3",
                        "execution_baseline=" + COMMIT, "supersedes=" + (variant.equals("supersede") ? "SC-00:" + "e".repeat(64) : "none"),
                        "retention_destination=" + DEST, "retention_receipt=" + (variant.equals("git") ? "git:Owner/Retention" : "owner-channel"),
                        "reconciled_cleanup_ledger=none", "guest=" + LINUX + "|" + GUID + "|" + MACHINE,
                        "case=d8-reboot|D-8-identity|" + LINUX + "|" + ID + "|2|before-reboot:record+after-reboot:record|d8-identity.txt|raw+sanitized",
                        "case=vh5-initial|V-H-5|" + LINUX + "|" + VH + "|3|initial:record|vh.txt|raw") + "\n"
                        + (variant.equals("deferral") ? "deferral=d8-reboot|1|D4-99\n" : "");
                schedule = sched.getBytes(StandardCharsets.UTF_8);
                Files.write(sf, schedule);
            }
            record = recordText(prov ? "provision" : "record", "3", prov ? "none" : PersistentGuard.sha256(schedule),
                    prov ? "unprovisioned" : MACHINE, prov ? "none" : "D-8-identity,V-H-5",
                    prov ? "media,provision,setup" : "setup,authority,record,resume,export,cleanup", media,
                    "workspace_gb=140,free_floor_gb=30,active_guests=1", "2099-01-01T00:00:00Z").getBytes(StandardCharsets.UTF_8);
            Files.write(rf, record);
        }

        static String recordText(String stage, String generation, String scheduleSha, String machine, String schedules, String operations,
                                 String media, String resources, String until) {
            return String.join("\n", "record=PV-01", "owner_decision=" + FIXTURE_DECISION, "classification=" + PersistentGuard.CLASSIFICATION,
                    "grants=" + PersistentGuard.GRANTS, "stage=" + stage, "generation=" + generation, "implementation_commit=" + COMMIT,
                    "procedure_sha256=" + PROC, "build_sha256=" + BUILD, "scripts_sha256=" + SCRIPTS, "jdk=" + JDK, "host_machine_sha256=" + HOST,
                    "guests=" + LINUX + ":ubuntu-24.04:2:4096:40:" + machine, "media=" + media, "schedules=" + schedules, "operations=" + operations,
                    "workspace=F:\\GAS-GateB", "evidence=F:\\GAS-GateB\\Evidence", "resources=" + resources, "valid_from=2026-01-01T00:00:00Z",
                    "valid_until=" + until, "schedule_sha256=" + scheduleSha) + "\n";
        }

        void rewriteRecord(String from, String to) throws IOException {
            String t = new String(record, StandardCharsets.UTF_8);
            check(t.contains(from), "CP-45 fixture: record mutation anchor " + from);
            record = t.replace(from, to).getBytes(StandardCharsets.UTF_8);
            Files.write(repo.resolve(PersistentGuard.RECORD), record);
        }

        PersistentGuard.Request host(String op, String guest, String script) {
            return new PersistentGuard.Request(null, op, guest, true, HOST, COMMIT, true, PROC, now, build, SCRIPTS, JDK, script, minimumGeneration,
                    SOURCES, SOURCES);
        }

        PersistentGuard.Request guest(String schedule, String op) {
            return new PersistentGuard.Request(schedule, op, LINUX, false, MACHINE, COMMIT, true, PROC, now, build, SCRIPTS, JDK, null,
                    minimumGeneration, SOURCES, SOURCES);
        }

        OwnerDigestChannel.Reading hostReading() {
            return new OwnerDigestChannel.Reading("selfcheck-manufactured-owner-channel", PersistentGuard.sha256(record), "manufactured");
        }

        String descriptor() {
            return OwnerDigestChannel.descriptor(SelfCheck.lenient(new String(record, StandardCharsets.UTF_8)), LINUX, PersistentGuard.sha256(record));
        }

        OwnerDigestChannel.Reading guestReading() {
            String d = descriptor();
            return new OwnerDigestChannel.Reading("selfcheck-manufactured-medium", PersistentGuard.sha256(record), "manufactured",
                    new OwnerDigestChannel.Medium(OwnerDigestChannel.parseDescriptor(d), record.clone(),
                            PersistentGuard.sha256(d.getBytes(StandardCharsets.US_ASCII)), "manufactured"));
        }

        PersistentGuard.Verdict admitHost(String op, String guest, String script) {
            return PersistentGuard.evaluate(repo, host(op, guest, script), hostReading());
        }

        EvidenceMain.Effects effects() {
            return new EvidenceMain.Effects((r, op, g, sc) -> PersistentGuard.evaluate(r, host(op, g, sc), hostReading()),
                    () -> new OwnerDigestChannel.Reading("selfcheck-manufactured-retention-approval", retentionApproval, "manufactured"),
                    s -> s.equals(DEST) ? dest : dir.resolve("unmapped-destination"), p -> "5eed1e55");
        }

        Path ledger() throws IOException {
            return Files.createDirectories(ws.resolve("Authority")).resolve("attachments.txt");
        }
    }

    /** Runs one EvidenceMain verb in the world; returns exit code and output. */
    record Run(int exit, String out) {
        boolean has(String s) {
            return out.contains(s);
        }
    }

    static Run ev(World w, String... args) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int code;
        try (PrintStream p = new PrintStream(b, true, StandardCharsets.UTF_8)) {
            code = EvidenceMain.run(args, w.effects(), p);
        } catch (IOException | RuntimeException e) {
            code = 99;
            b.writeBytes(("EXCEPTION " + e).getBytes(StandardCharsets.UTF_8));
        }
        return new Run(code, b.toString(StandardCharsets.UTF_8));
    }

    static Path tempWorld(String variant) throws IOException {
        return Files.createTempDirectory("gateb-cp45-" + variant + "-").toRealPath();
    }

    static void delete(Path p) throws IOException {
        if (!Files.exists(p, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (var w = Files.walk(p)) {
            for (Path q : w.sorted(java.util.Comparator.reverseOrder()).toList()) {
                q.toFile().setWritable(true);
                Files.deleteIfExists(q);
            }
        }
    }

    // ---- composition B: provision -----------------------------------------------------------------------------------

    static void compositionB() throws IOException {
        Path d = tempWorld("provision");
        try {
            World w = new World(d, "provision");
            PersistentGuard.Verdict v = w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1");
            List<String> out = v.authorized() ? PersistentGuardMain.output(v, "provision", LINUX) : List.of();
            check(v.authorized() && v.schedule() == null && out.contains("ADMITTED stage=provision") && out.contains("ADMITTED schedule_id=none"),
                    "CP-45 B positive: an authenticated provision record with the empty evidence contract is admitted for provisioning an unprovisioned"
                            + " guest through the production composition, carrying no schedule (" + v.detail() + ")");
            check(w.admitHost("setup", null, "gateb/vm/01-CreateFolders.ps1").authorized() && w.admitHost("media", null, "gateb/vm/02-VerifyMedia.ps1").authorized(),
                    "CP-45 B positive: folder creation (setup) and media verification are admitted in the provision stage");
            Consumer<Object[]> refused = x -> check(!((PersistentGuard.Verdict) x[1]).authorized(), "CP-45 B " + x[0] + " -> refused ("
                    + ((PersistentGuard.Verdict) x[1]).detail() + ")");
            // 1 inserted recording authority
            w.rewriteRecord("schedules=none", "schedules=V-H-5");
            refused.accept(new Object[] {"1 inserted recording authority (schedules=V-H-5 in a provision record)", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.rewriteRecord("schedules=V-H-5", "schedules=none");
            w.rewriteRecord("operations=media,provision,setup", "operations=media,provision,setup,record");
            refused.accept(new Object[] {"1b inserted record operation", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.rewriteRecord("operations=media,provision,setup,record", "operations=media,provision,setup");
            // 2 inserted recorder case: an evidence contract next to a provision record
            Files.writeString(w.repo.resolve(EvidenceSchedule.FILE), "schema=" + EvidenceSchedule.SCHEMA + "\n");
            refused.accept(new Object[] {"2 inserted recorder case (an evidence schedule present with a provision record)",
                    w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            Files.delete(w.repo.resolve(EvidenceSchedule.FILE));
            // 3 guest recorder invocation
            refused.accept(new Object[] {"3 guest recorder invocation under provision authority", PersistentGuard.evaluate(w.repo,
                    w.guest("V-H-5", "record"), w.guestReading())});
            // 4 unauthorized guest
            refused.accept(new Object[] {"4 unauthorized guest", w.admitHost("provision", "GAS-GateB-Other", "gateb/vm/03-CreateVms.ps1")});
            // 5 wrong stage
            w.rewriteRecord("stage=provision", "stage=record");
            refused.accept(new Object[] {"5 wrong stage (stage=record with the empty contract)", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.rewriteRecord("stage=record", "stage=provision");
            w.rewriteRecord("schedule_sha256=none", "schedule_sha256=" + "5".repeat(64));
            refused.accept(new Object[] {"5b wrong stage contract (provision record naming an evidence schedule)", w.admitHost("provision", LINUX,
                    "gateb/vm/03-CreateVms.ps1")});
            w.rewriteRecord("schedule_sha256=" + "5".repeat(64), "schedule_sha256=none");
            // 6 wrong operation
            refused.accept(new Object[] {"6 wrong operation (checkpoint)", w.admitHost("checkpoint", LINUX, "gateb/vm/05-Checkpoint.ps1")});
            refused.accept(new Object[] {"6b authority medium under provision", w.admitHost("authority", LINUX, "gateb/vm/07-AuthorityMedium.ps1")});
            // 7 wrong generation
            w.minimumGeneration = 4;
            refused.accept(new Object[] {"7 wrong authority generation (machine already admitted generation 4)", w.admitHost("provision", LINUX,
                    "gateb/vm/03-CreateVms.ps1")});
            w.minimumGeneration = 0;
            // 8 wrong execution identity
            w.build = "9".repeat(64);
            refused.accept(new Object[] {"8 wrong execution identity (build)", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.build = BUILD;
            // 9 expired
            w.now = Instant.parse("2100-01-01T00:00:00Z");
            refused.accept(new Object[] {"9 expired authority", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.now = Instant.now();
            // 10 weakened resource limit
            w.rewriteRecord("workspace_gb=140", "workspace_gb=150");
            refused.accept(new Object[] {"10 weakened resource limit (workspace_gb=150)", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
            w.rewriteRecord("workspace_gb=150", "workspace_gb=140");
            // 11-13 export completion, retention approval, destructive cleanup
            refused.accept(new Object[] {"11 attempted export completion (export operation)", w.admitHost("export", LINUX, "gateb/vm/06-ExportEvidence.ps1")});
            Run ex = ev(w, "export-verify", w.repo.toString(), LINUX, GUID, w.ws.resolve("Evidence/x").toString(), w.ledger().toString(),
                    "gateb/vm/06-ExportEvidence.ps1");
            check(ex.exit() == 3, "CP-45 B 11b export-verify under provision authority exits 3 (" + ex.out().strip() + ")");
            Run rc = ev(w, "receipt", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", "full", LINUX + "=" + GUID);
            check(rc.exit() == 3, "CP-45 B 12 attempted retention approval (receipt) under provision authority exits 3 (" + rc.out().strip() + ")");
            Run cl = ev(w, "cleanup-plan", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", "full", LINUX + "=" + GUID);
            check(cl.exit() == 3, "CP-45 B 13 attempted destructive cleanup under provision authority exits 3 (" + cl.out().strip() + ")");
            w.rewriteRecord("operations=media,provision,setup", "operations=media,provision,setup,cleanup");
            refused.accept(new Object[] {"13b provision record listing cleanup", w.admitHost("provision", LINUX, "gateb/vm/03-CreateVms.ps1")});
        } finally {
            delete(d);
        }
    }

    // ---- composition C: registration, recording, export -------------------------------------------------------------

    /** Opens an attempt phase through the production recorder admission; writes members; optionally closes it. */
    static String record(World w, String recorder, String schedule, String recording, Map<String, String> members, String status) throws IOException {
        PersistentGuard.Request rq = w.guest(schedule, "record");
        PersistentGuard.Verdict v = PersistentGuard.evaluate(w.repo, rq, w.guestReading());
        if (!v.authorized()) {
            return v.detail();
        }
        String why = PersistentRequests.openAttempt(v, rq, recorder, w.mount, recording);
        if (why != null) {
            return why;
        }
        var x = (EvidenceSchedule.Recording) EvidenceSchedule.parseRecording(recording);
        Path dir = w.mount.resolve(x.attemptPath(v.schedule().id()));
        for (var m : members.entrySet()) {
            Files.writeString(dir.resolve(m.getKey()), m.getValue());
        }
        if (status != null) {
            PersistentRequests.closeAttempt(dir, x, status);
        }
        return null;
    }

    static String member(World w, String c, int n, String extra) {
        return "EVENT=recorded AUTHORITY=PV-01 GENERATION=3 RECORD_SHA256=" + PersistentGuard.sha256(w.record) + " SCHEDULE_SHA256="
                + PersistentGuard.sha256(w.schedule) + " CASE=" + c + " ATTEMPT=" + n + "\n" + extra;
    }

    /** The host ATTACHED line for the world's medium (what 07 writes). */
    static void attach(World w) throws IOException {
        String d = w.descriptor();
        Files.writeString(w.ledger(), "2026-12-10T00:00:00Z ATTACHED vm=" + GUID + " guest=" + LINUX + " generation=3 record=PV-01 record_sha256="
                + PersistentGuard.sha256(w.record) + " descriptor_sha256=" + PersistentGuard.sha256(d.getBytes(StandardCharsets.US_ASCII)) + " medium_sha256="
                + "6".repeat(64) + "\n", StandardCharsets.US_ASCII, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    }

    static Run register(World w, String... attempts) throws IOException {
        List<String> a = new ArrayList<>(List.of("register", w.repo.toString(), LINUX, GUID, w.ledger().toString(), "record", "gateb/vm/08-StartGuest.ps1"));
        a.addAll(List.of(attempts));
        return ev(w, a.toArray(String[]::new));
    }

    /** Builds the export directory the way 06 does: exact copy, manifest, sanitized publication, volume root listing. */
    static Path export(World w, String label) throws IOException {
        Path exp = Files.createDirectories(w.ws.resolve("Evidence").resolve(label));
        Path src = w.mount.resolve("SC-01");
        StringBuilder sums = new StringBuilder();
        try (var walk = Files.walk(src)) {
            for (Path f : walk.filter(Files::isRegularFile).sorted().toList()) {
                String rel = src.relativize(f).toString().replace('\\', '/');
                Path out = exp.resolve("exact").resolve(rel);
                Files.createDirectories(out.getParent());
                Files.copy(f, out);
                sums.append(PersistentGuard.sha256(Files.readAllBytes(out))).append("  exact\\").append(rel.replace('/', '\\')).append("\n");
                if (rel.startsWith("d8-reboot/") && rel.endsWith(".txt") && !rel.contains("/ADMISSION-")) {
                    Path pub = exp.resolve("published").resolve(rel);
                    Files.createDirectories(pub.getParent());
                    Files.writeString(pub, Files.readString(out).replaceAll("VALID (\\S+)", "VALID sha256:" + "9".repeat(64)));
                }
            }
        }
        Files.writeString(exp.resolve("SHA256SUMS-exact.txt"), sums.toString());
        try (var st = Files.list(w.mount)) {
            Files.write(exp.resolve("VOLUME-ROOT.txt"), st.map(p -> p.getFileName().toString()).sorted().toList());
        }
        return exp;
    }

    static Run verify(World w, Path exp, String guid) throws IOException {
        return ev(w, "export-verify", w.repo.toString(), LINUX, guid, exp.toString(), w.ledger().toString(), "gateb/vm/06-ExportEvidence.ps1");
    }

    /** The standard recorded population: d8-reboot COMPLETE at a1 (two phases); vh5-initial FAILED at a1. */
    static World recorded(Path d, String variant) throws IOException {
        World w = new World(d, variant);
        attach(w);
        Run r = register(w, variant.equals("deferral") ? new String[] {"vh5-initial/a1"} : new String[] {"d8-reboot/a1", "vh5-initial/a1"});
        check(r.exit() == 0 && r.has("REGISTERED"), "CP-45 C durable launch registration appended before start (" + r.out().strip() + ")");
        if (!variant.equals("deferral")) {
            check(record(w, ID, "D-8-identity", "d8-reboot/a1/before-reboot", Map.of("d8-identity.txt", member(w, "d8-reboot", 1, "MACHINE VALID raw-1\n")), null) == null
                            && record(w, ID, "D-8-identity", "d8-reboot/a1/after-reboot", Map.of(), "COMPLETE") == null,
                    "CP-45 C recorder admission through the production composition: d8-reboot/a1 two phases, COMPLETE");
        }
        check(record(w, VH, "V-H-5", "vh5-initial/a1/initial", Map.of("vh.txt", member(w, "vh5-initial", 1, "")), "FAILED") == null,
                "CP-45 C recorder admission: vh5-initial/a1 FAILED (an adverse attempt)");
        return w;
    }

    static void compositionC() throws IOException {
        Path d = tempWorld("record");
        try {
            World w = recorded(d, "record");
            Path exp = export(w, "SC-01-Linux");
            Run ok = verify(w, exp, GUID);
            check(ok.exit() == 0 && ok.has("VERIFIED") && ok.has("CASE d8-reboot COMPLETE at a1") && ok.has("ATTEMPT vh5-initial/a1 FAILED"),
                    "CP-45 C positive: registration -> recorder admission -> export verification of the complete single-generation population ("
                            + ok.out().strip() + ")");
            // Mutations of the exported copy (fresh copies per control).
            int[] k = {0};
            java.util.function.BiFunction<String, Consumer<Path>, Run> mut = (label, m) -> {
                try {
                    Path c = w.ws.resolve("Evidence").resolve("mut-" + (k[0]++));
                    copyTree(exp, c);
                    m.accept(c);
                    return verify(w, c, GUID);
                } catch (IOException e) {
                    return new Run(99, e.toString());
                }
            };
            Consumer<Object[]> refused = x -> check(((Run) x[1]).exit() == 4, "CP-45 C " + x[0] + " -> export refused, stays INCOMPLETE ("
                    + firstProblem(((Run) x[1]).out()) + ")");
            String adm = "exact/d8-reboot/a1/ADMISSION-before-reboot.txt";
            refused.accept(new Object[] {"incorrect build digest", mut.apply("b", c -> edit(c.resolve(adm), "BUILD_SHA256=" + BUILD, "BUILD_SHA256=" + "9".repeat(64)))});
            refused.accept(new Object[] {"incorrect scripts digest", mut.apply("s", c -> edit(c.resolve(adm), "SCRIPTS_SHA256=" + SCRIPTS, "SCRIPTS_SHA256=" + "8".repeat(64)))});
            refused.accept(new Object[] {"incorrect JDK identity", mut.apply("j", c -> edit(c.resolve(adm), "JDK=" + JDK, "JDK=17.0.1"))});
            refused.accept(new Object[] {"incorrect generation", mut.apply("g", c -> edit(c.resolve(adm), "GENERATION=3", "GENERATION=2"))});
            refused.accept(new Object[] {"incorrect guest identity (machine)", mut.apply("m", c -> edit(c.resolve(adm), "GUEST_MACHINE=" + MACHINE,
                    "GUEST_MACHINE=" + "e".repeat(64)))});
            refused.accept(new Object[] {"incorrect attachment identity (medium descriptor not attached)", mut.apply("a", c -> edit(c.resolve(adm),
                    "MEDIUM_DESCRIPTOR_SHA256=", "MEDIUM_DESCRIPTOR_SHA256=0"))});
            refused.accept(new Object[] {"incorrect VM identity (another VM GUID)", verify(w, exp, "99999999-2222-3333-4444-555555555555")});
            refused.accept(new Object[] {"unexpected admission-shaped member", mut.apply("u", c -> write(c.resolve("exact/vh5-initial/a1/ADMISSION-extra.txt"),
                    "ADMISSION forged\n"))});
            refused.accept(new Object[] {"unexpected admission-shaped member (case variant)", mut.apply("u2", c -> write(c.resolve(
                    "exact/vh5-initial/a1/admission-initial.txt"), "x\n"))});
            refused.accept(new Object[] {"missing raw member", mut.apply("r", c -> rm(c.resolve("exact/d8-reboot/a1/d8-identity.txt")))});
            refused.accept(new Object[] {"missing sanitized member", mut.apply("p", c -> rm(c.resolve("published/d8-reboot/a1/d8-identity.txt")))});
            refused.accept(new Object[] {"unauthorized deferral (DEFERRED marker)", mut.apply("d", c -> write(c.resolve("exact/vh5-initial/a1/DEFERRED"), "x\n"))});
            refused.accept(new Object[] {"unsupported continuation: another schedule's directory on the evidence volume", mut.apply("v", c -> write(
                    c.resolve("VOLUME-ROOT.txt"), "SC-00\nSC-01\n"))});
            refused.accept(new Object[] {"missing predecessor (a1 omitted while a2 exists)", mut.apply("pred", c -> {
                try {
                    copyTree(c.resolve("exact/vh5-initial/a1"), c.resolve("exact/vh5-initial/a2"));
                    delete(c.resolve("exact/vh5-initial/a1"));
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            })});
            refused.accept(new Object[] {"conflicting predecessor (a1 admission of another schedule digest)", mut.apply("conf", c -> edit(
                    c.resolve("exact/vh5-initial/a1/ADMISSION-initial.txt"), "SCHEDULE_SHA256=" + PersistentGuard.sha256(w.schedule),
                    "SCHEDULE_SHA256=" + "f".repeat(64)))});
            // Registration boundary: an attempt with evidence but no durable registration; a registered launch without evidence.
            Path a2 = w.mount.resolve("SC-01/vh5-initial/a2");
            String unreg = record(w, VH, "V-H-5", "vh5-initial/a2/initial", Map.of("vh.txt", member(w, "vh5-initial", 2, "")), "COMPLETE");
            Path e2 = export(w, "unregistered");
            Run u = verify(w, e2, GUID);
            check(unreg == null && u.exit() == 4 && u.has("unregistered attempt vh5-initial/a2"),
                    "CP-45 C unregistered attempt (evidence without a durable host launch registration) -> refused (" + firstProblem(u.out()) + ")");
            delete(a2);
            Run reg = register(w, "vh5-initial/a2");
            Path e3 = export(w, "registered-no-evidence");
            Run r3 = verify(w, e3, GUID);
            check(reg.exit() == 0 && r3.exit() == 0 && r3.has("ATTEMPT vh5-initial/a2 " + EvidenceSchedule.UNRESOLVED)
                            && r3.has("CASE vh5-initial NOT SUCCESSFUL: last attempt a2 " + EvidenceSchedule.UNRESOLVED),
                    "CP-45 C missing registered newest attempt / interrupted before guest publication -> preserved as " + EvidenceSchedule.UNRESOLVED
                            + ", never erased, never success (" + r3.out().strip() + ")");
            check(record(w, VH, "V-H-5", "vh5-initial/a2/initial+resumes=a1", Map.of(), null) != null,
                    "CP-45 C a resume of an attempt that ended FAILED is refused by recorder admission");
            check(record(w, VH, "V-H-5", "vh5-initial/a2/initial", Map.of("vh.txt", member(w, "vh5-initial", 2, "")), null) == null,
                    "CP-45 C registered a2 admitted on the guest (launched)");
            Run r4 = verify(w, export(w, "launched-no-terminal"), GUID);
            check(r4.exit() == 0 && r4.has("ATTEMPT vh5-initial/a2 INTERRUPTED"),
                    "CP-45 C registered launch without terminal result -> INTERRUPTED (preserved, not success) (" + r4.out().strip() + ")");
            check(!r4.has("vh5-initial/a3"), "CP-45 C never-started optional attempt (a3 permitted, never registered) is not required and not invented");
            Run dup = register(w, "vh5-initial/a2");
            check(dup.exit() == 4, "CP-45 C an attempt identity is never registered twice (" + firstProblem(dup.out()) + ")");
            Run skip = register(w, "d8-reboot/a3");
            check(skip.exit() == 4, "CP-45 C a registration beyond the schedule's maximum attempts is refused (" + firstProblem(skip.out()) + ")");
            // Foreign registration in the host ledger (another schedule) blocks rather than disappears.
            Files.writeString(w.ledger(), "2026-12-11T00:00:00Z LAUNCHED vm=" + GUID + " guest=" + LINUX + " generation=2 record=PV-01 record_sha256="
                    + "4".repeat(64) + " schedule=SC-00 schedule_sha256=" + "e".repeat(64) + " operation=record attempts=vh5-initial/a1\n",
                    java.nio.file.StandardOpenOption.APPEND);
            Run f = verify(w, exp, GUID);
            check(f.exit() == 4 && f.has("cross-generation continuation is DEFERRED"),
                    "CP-45 C unsupported continuation: an earlier generation's registration for this VM is preserved and blocks export ("
                            + firstProblem(f.out()) + ")");
        } finally {
            delete(d);
        }
        Path s = tempWorld("supersede");
        try {
            World w = new World(s, "supersede");
            PersistentGuard.Verdict v = w.admitHost("export", LINUX, "gateb/vm/06-ExportEvidence.ps1");
            check(!v.authorized() && v.detail().contains("DEFERRED"),
                    "CP-45 C unsupported successor continuation (supersedes) refused at authority admission; nothing records, exports or deletes ("
                            + v.detail() + ")");
        } finally {
            delete(s);
        }
        Path df = tempWorld("deferral");
        try {
            World w = recorded(df, "deferral");
            Run r = verify(w, export(w, "SC-01-Linux"), GUID);
            check(r.exit() == 0 && r.has("CASE d8-reboot " + EvidenceSchedule.DEFERRED),
                    "CP-45 C authorized deferral (schedule) classified non-success through export (" + r.out().strip() + ")");
            check(register(w, "d8-reboot/a1").exit() == 4, "CP-45 C a deferred case cannot be registered for launch");
        } finally {
            delete(df);
        }
    }

    // ---- composition D: retention, plan, start ----------------------------------------------------------------------

    /** A recorded, exported world with a guest folder, media, workspace records and the retained copy at the destination. */
    static World retained(Path d, String variant, String mode) throws IOException {
        World w = recorded(d, variant);
        Path exp = export(w, "SC-01-Linux");
        Files.writeString(exp.resolve("POPULATION.txt"), "VERIFIED\n");
        Files.writeString(exp.resolve("COMPLETE"), "export complete\n");
        Files.writeString(w.ws.resolve("vm-ids.txt"), LINUX + " " + GUID + "\n" + LINUX + "-System " + SYSTEM_DISK + "\n" + LINUX + "-Evidence "
                + EVIDENCE_DISK + "\n");
        Files.writeString(w.ws.resolve("workspace.id"), "\\\\?\\Volume{synthetic}\\\n");
        Files.writeString(w.ws.resolve("admitted-generations.txt"), "3 PV-01\n");
        Path linux = Files.createDirectories(w.ws.resolve("Linux/Virtual Machines"));
        Files.writeString(w.ws.resolve("Linux/" + LINUX + ".vhdx"), "system disk\n");
        Files.writeString(w.ws.resolve("Linux/" + LINUX + "-Evidence.vhdx"), "evidence disk\n");
        Files.writeString(linux.resolve(GUID.toUpperCase(java.util.Locale.ROOT) + ".vmcx"), "config\n");
        Files.createDirectories(w.ws.resolve("ISO"));
        Files.writeString(w.ws.resolve("ISO/ubuntu.iso"), "synthetic iso\n");
        retain(w, mode);
        return w;
    }

    /** The owner's retention: copies every member to the destination, writes the receipt, approves its digest. */
    static void retain(World w, String mode) throws IOException {
        Path sd = Files.createDirectories(w.dest.resolve("SC-01"));
        copyTree(w.ws.resolve("Evidence/SC-01-Linux"), sd.resolve("Evidence/SC-01-Linux"));
        String host = mode.equals("full") ? "HOST-full" : "HOST-scoped-Linux";
        Files.createDirectories(sd.resolve(host));
        Files.copy(w.ledger(), sd.resolve(host + "/attachments.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(w.ws.resolve("vm-ids.txt"), sd.resolve(host + "/vm-ids.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Run r = ev(w, "receipt", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", mode, LINUX + "=" + GUID);
        check(r.exit() == 0 && r.has("RECEIPT written"), "CP-45 D receipt over every retained member written for owner review (" + mode + ") ("
                + firstProblem(r.out()) + ")");
        w.retentionApproval = PersistentGuard.sha256(Files.readAllBytes(sd.resolve(EvidenceSchedule.receiptName(mode, Map.of(LINUX, GUID)))));
        Files.writeString(w.dir.resolve("retention-approval.txt"), w.retentionApproval);
    }

    static Run plan(World w, String mode) {
        return ev(w, "cleanup-plan", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", mode, LINUX + "=" + GUID);
    }

    static String planSha(Run r) {
        return r.out().lines().filter(l -> l.startsWith("PLAN-SHA256 ")).map(l -> l.substring(12)).findFirst().orElse("none");
    }

    static void compositionD() throws IOException {
        Path d = tempWorld("retain-full");
        try {
            World w = retained(d, "record", "full");
            Run full = plan(w, "full");
            String sha = planSha(full);
            check(full.exit() == 0 && full.has("PLAN vm=" + LINUX + "|" + GUID) && full.has("PLAN file=ISO/ubuntu.iso|")
                            && full.has("PLAN file=Linux/" + LINUX + ".vhdx|12|disk:" + SYSTEM_DISK) && full.has("PLAN dir=Evidence/SC-01-Linux")
                            && !full.has("admitted-generations"),
                    "CP-45 D 2 valid full cleanup plan derived from the verified, owner-approved retention population (" + sha + ")");
            check(!Files.exists(w.dest.resolve("SC-01/cleanup-ledger.txt")), "CP-45 D 15/21 deriving and showing the plan (before confirmation) writes"
                    + " no cleanup-start marker");
            Run scopedWithFull = plan(w, "scoped");
            check(scopedWithFull.exit() == 4 && scopedWithFull.has("no retention receipt"),
                    "CP-45 D 3/9 singleton full vs scoped: the full receipt (one guest) does not authorize a scoped cleanup, and the mode is never"
                            + " inferred from the guest count (" + firstProblem(scopedWithFull.out()) + ")");
            Consumer<Object[]> refused = x -> check(((Run) x[1]).exit() != 0, "CP-45 D " + x[0] + " -> refused, nothing marked ("
                    + firstProblem(((Run) x[1]).out()) + ")");
            // 4, 5, 6: earlier, unexpected and incomplete exports
            Files.createDirectories(w.ws.resolve("Evidence/SC-00-Linux/exact"));
            refused.accept(new Object[] {"4 earlier unpreserved schedule evidence (Evidence/SC-00-Linux)", plan(w, "full")});
            delete(w.ws.resolve("Evidence/SC-00-Linux"));
            Files.createDirectories(w.ws.resolve("Evidence/operator-copy"));
            refused.accept(new Object[] {"5 unexpected export directory (full)", plan(w, "full")});
            delete(w.ws.resolve("Evidence/operator-copy"));
            Files.writeString(w.ws.resolve("Evidence/SC-01-Linux/INCOMPLETE"), "interrupted\n");
            refused.accept(new Object[] {"6 INCOMPLETE export", plan(w, "full")});
            Files.delete(w.ws.resolve("Evidence/SC-01-Linux/INCOMPLETE"));
            // 7, 8: retained bytes
            Path rs = w.dest.resolve("SC-01/Evidence/SC-01-Linux/published/d8-reboot/a1/d8-identity.txt");
            byte[] keep = Files.readAllBytes(rs);
            Files.delete(rs);
            refused.accept(new Object[] {"7 missing retained sanitized member", plan(w, "full")});
            Files.write(rs, keep);
            Path rr = w.dest.resolve("SC-01/Evidence/SC-01-Linux/exact/vh5-initial/a1/vh.txt");
            byte[] raw = Files.readAllBytes(rr);
            Files.writeString(rr, "altered\n");
            refused.accept(new Object[] {"8 altered retained raw member", plan(w, "full")});
            Files.write(rr, raw);
            Files.writeString(w.dest.resolve("SC-01/Evidence/SC-01-Linux/extra.txt"), "x\n");
            refused.accept(new Object[] {"8b unexpected retained member", plan(w, "full")});
            Files.delete(w.dest.resolve("SC-01/Evidence/SC-01-Linux/extra.txt"));
            // 10 unapproved receipt
            String approved = w.retentionApproval;
            w.retentionApproval = "0".repeat(64);
            refused.accept(new Object[] {"10 unapproved receipt", plan(w, "full")});
            w.retentionApproval = null;
            refused.accept(new Object[] {"10b no owner approval available", plan(w, "full")});
            w.retentionApproval = approved;
            // 14 redirected destination
            Path link = w.dir.resolve("redirect");
            boolean linked = SelfCheck.directoryLink(link, w.dest);
            EvidenceMain.Effects real = w.effects();
            EvidenceMain.Effects redirected = new EvidenceMain.Effects(real.admitter(), real.retentionApproval(), s -> link, real.volumeId());
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            int code = EvidenceMain.run(new String[] {"cleanup-plan", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", "full",
                    LINUX + "=" + GUID}, redirected, new PrintStream(b, true, StandardCharsets.UTF_8));
            check(linked && code == 4 && b.toString(StandardCharsets.UTF_8).contains("redirected"),
                    "CP-45 D 14 redirected retention destination (link or junction) -> refused (" + firstProblem(b.toString(StandardCharsets.UTF_8)) + ")");
            // 18 changed evidence population after confirmation
            Path extra = w.ws.resolve("Linux/Virtual Machines/" + GUID + ".vmrs");
            Files.writeString(extra, "saved state\n");
            Run changed = ev(w, "cleanup-start", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", sha, "full", LINUX + "=" + GUID);
            check(changed.exit() == 4 && changed.has("differs from the confirmed plan") && !Files.exists(w.dest.resolve("SC-01/cleanup-ledger.txt")),
                    "CP-45 D 18 changed population after confirmation -> cleanup-start refuses, no start marker (" + firstProblem(changed.out()) + ")");
            Files.delete(extra);
            Files.writeString(w.ws.resolve("Linux/stray.txt"), "x\n");
            refused.accept(new Object[] {"18b unattributable file in the guest folder", plan(w, "full")});
            Files.delete(w.ws.resolve("Linux/stray.txt"));
            // start, then interruption
            Run start = ev(w, "cleanup-start", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", sha, "full", LINUX + "=" + GUID);
            Path pf = w.dest.resolve("SC-01/cleanup-plan-" + sha + ".txt");
            check(start.exit() == 0 && Files.exists(pf) && PersistentGuard.sha256(Files.readAllBytes(pf)).equals(sha),
                    "CP-45 D positive: cleanup-start re-derives the identical plan after confirmation, preserves it create-new and marks STARTED");
            Path ledger = w.dest.resolve("SC-01/cleanup-ledger.txt");
            Files.writeString(ledger, "2026-12-12T00:00:00Z DELETED plan=" + sha + " line=9\n", java.nio.file.StandardOpenOption.APPEND);
            Run again = plan(w, "full");
            check(again.exit() == 4 && again.has("started and did not complete") && again.has("recorded outcomes: [") && again.has("no automatic retry"),
                    "CP-45 D 16 interrupted cleanup with its exact prior ledger -> refused, reporting the exact prior plan and outcomes ("
                            + firstProblem(again.out()) + ")");
            Files.writeString(ledger, "2026-12-12T00:00:01Z DELETED plan=" + sha + " line=999\n", java.nio.file.StandardOpenOption.APPEND);
            Run conflict = plan(w, "full");
            check(conflict.exit() == 4 && conflict.has("CONFLICTING"), "CP-45 D 17 conflicting interruption ledger -> refused as CONFLICTING ("
                    + firstProblem(conflict.out()) + ")");
        } finally {
            delete(d);
        }
        Path sc = tempWorld("retain-scoped");
        try {
            World w = retained(sc, "record", "scoped");
            Files.createDirectories(w.ws.resolve("Evidence/unrelated-archive"));
            Run scoped = plan(w, "scoped");
            check(scoped.exit() == 0 && scoped.has("PLAN vm=" + LINUX) && scoped.has("PLAN file=Linux/") && !scoped.has("PLAN file=ISO/")
                            && !scoped.has("PLAN file=Evidence/") && !scoped.has("PLAN file=Authority/") && !scoped.has("unrelated-archive"),
                    "CP-45 D 1/20 valid scoped plan: only the guest's VM and folder; media, Authority, the export and unrelated evidence are preserved");
            Run fullWithScoped = plan(w, "full");
            check(fullWithScoped.exit() == 4, "CP-45 D 3/9 a scoped receipt does not authorize a full cleanup of the same single guest ("
                    + firstProblem(fullWithScoped.out()) + ")");
            Files.createDirectories(w.ws.resolve("Evidence/SC-00-Linux"));
            Run amb = plan(w, "scoped");
            check(amb.exit() == 4, "CP-45 D 4b scoped cleanup with an earlier export of the same guest not covered by the receipt (ambiguous) -> refused ("
                    + firstProblem(amb.out()) + ")");
        } finally {
            delete(sc);
        }
        Path g = tempWorld("git");
        try {
            World w = new World(g, "git");
            Run r = ev(w, "cleanup-plan", w.repo.toString(), w.ws.toString(), "gateb/vm/09-Cleanup.ps1", "full", LINUX + "=" + GUID);
            check(r.exit() == 3 && r.has("remote Git durability is not verifiable"),
                    "CP-45 D 11/12/13 git-backed retention (invented local origin, local commit without verified remote durability, missing git content)"
                            + " -> refused before any verification: the model is unsupported (deferred) (" + firstProblem(r.out()) + ")");
        } finally {
            delete(g);
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------

    static String firstProblem(String out) {
        return out.lines().filter(l -> l.startsWith("PROBLEM ")).findFirst().orElse(out.strip().lines().findFirst().orElse(""));
    }

    static void copyTree(Path from, Path to) throws IOException {
        try (var w = Files.walk(from)) {
            for (Path f : w.toList()) {
                Path t = to.resolve(from.relativize(f).toString());
                if (Files.isDirectory(f)) {
                    Files.createDirectories(t);
                } else {
                    Files.createDirectories(t.getParent());
                    Files.copy(f, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    static void edit(Path f, String from, String to) {
        try {
            String t = Files.readString(f);
            check(t.contains(from), "CP-45 fixture: mutation anchor " + from + " in " + f.getFileName());
            Files.writeString(f, t.replace(from, to));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static void write(Path f, String t) {
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, t);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static void rm(Path f) {
        try {
            Files.delete(f);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static void run() throws IOException {
        compositionB();
        compositionC();
        compositionD();
    }

    /**
     * For the PowerShell production controls: {@code world <dir> <variant> [full|scoped]} builds a world (retained when a
     * mode is given); {@code guard <dir> <operation> <guest|->} prints the production guard output for the world's
     * record; {@code evidence <dir> <EvidenceMain args...>} runs one EvidenceMain verb in the world. Refuses outside the
     * temporary directory or for a record without the fixture decision.
     */
    public static void main(String[] a) throws IOException {
        Path dir = Path.of(a[1]).toAbsolutePath();
        Path tmp = Path.of(System.getProperty("java.io.tmpdir")).toRealPath();
        Files.createDirectories(dir);
        if (!dir.toRealPath().startsWith(tmp)) {
            System.out.println("PROBLEM fixture worlds live only under " + tmp);
            System.exit(70);
        }
        String variant = a[0].equals("world") ? a[2] : Files.exists(dir.resolve("variant.txt")) ? Files.readString(dir.resolve("variant.txt")).strip() : "record";
        if (a[0].equals("world")) {
            Files.writeString(dir.resolve("variant.txt"), variant);
            World w = a.length > 3 ? retained(dir, variant, a[3]) : variant.equals("provision") ? new World(dir, variant) : recorded(dir, variant);
            System.out.println("WORLD " + w.dir + " repo=" + w.repo + " ws=" + w.ws + " dest=" + w.dest);
            System.exit(SelfCheck.failures() == 0 ? 0 : 1);
        }
        World w = new World(dir, variant);
        if (!new String(w.record, StandardCharsets.UTF_8).contains("\nowner_decision=" + FIXTURE_DECISION + "\n")) {
            System.out.println("PROBLEM not a fixture record");
            System.exit(70);
        }
        if (a[0].equals("guard")) {
            String guest = a[3].equals("-") ? null : a[3];
            PersistentGuard.Verdict v = w.admitHost(a[2], guest, a.length > 4 ? a[4] : "gateb/vm/03-CreateVms.ps1");
            if (!v.authorized()) {
                System.err.println(v.detail());
                System.exit(3);
            }
            PersistentGuardMain.output(v, a[2], guest).forEach(System.out::println);
            System.exit(0);
        }
        if (a[0].equals("evidence")) {
            String[] rest = java.util.Arrays.copyOfRange(a, 2, a.length);
            System.exit(EvidenceMain.run(rest, w.effects(), System.out));
        }
        System.exit(64);
    }

}
