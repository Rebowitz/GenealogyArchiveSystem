package gateb.run;

import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.fo.FoAnalyzer;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.harness.ProcessOracle;
import gateb.run.RunMode.Outcome;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.security.PasswordHasher;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * TEST-ONLY Proof 2 cases (b), (d), (e), (f), (g) on local volumes, (l), (m), (n) and (p) (plan §5.7; contract §12
 * Proof 2), run by {@link Proof2Runner} with its world, subjects and observer. Common failure criteria are those of
 * {@link Proof2Runner}. Seams are labelled: the Java filesystem-block seam is never credited as a kernel stall
 * (OD-R5); the Linux kernel stall is a device-mapper {@code suspend} of the stall volume's device (the file system is
 * frozen, so writes and renames block inside the kernel), confirmed from {@code /proc/<pid>/task/*}/stat (state D) and
 * wchan. Fixtures set by the harness are stated in each case's evidence.
 */
final class Proof2Extra {

    private static final Duration T = Proof2Runner.T;
    /** The O check (prefix) statement of an EDT: the pre-acquisition hook fires only for it, never for a T-1 UPDATE. */
    private static final String OCHECK = "%FOR NO KEY UPDATE%";

    private final Proof2Runner p;

    Proof2Extra(Proof2Runner p) {
        this.p = p;
    }

    // ---- shared helpers ----------------------------------------------------------------------------------------------

    private String sq(String sql) throws SQLException {
        try (Connection c = p.w.superConnection(p.w.database()); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? String.valueOf(rs.getString(1)) : "none";
        }
    }

    private void sx(String sql) throws SQLException {
        try (Connection c = p.w.superConnection(p.w.database()); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private Map<String, String> adminActor() {
        return Map.of("GATEB_ADMIN_ACTOR_ID", p.app.admin.userId().toString(), "GATEB_ADMIN_ACTOR_NAME", p.app.admin.label());
    }

    private static Map<String, String> merge(Map<String, String> a, Map<String, String> b) {
        Map<String, String> m = new LinkedHashMap<>(a);
        m.putAll(b);
        return m;
    }

    private UUID opByKey(String key) throws Exception {
        for (int i = 0; i < 400; i++) {
            String v = sq("SELECT operation_id FROM gas.file_operation WHERE item_key = '" + key + "'");
            if (!"none".equals(v)) {
                return UUID.fromString(v);
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException("operation " + key + " not established");
    }

    /** {state, interval, target_created, staging_cleaned, Q rows, open U rows, target hash} of an operation. */
    private String snapshot(UUID op) throws Exception {
        return sq("SELECT state || '/' || coalesce(effect_interval_id::text, '-') || '/' || target_created || '/' || staging_cleaned "
                + "FROM gas.file_operation WHERE operation_id = '" + op + "'")
                + " Q=" + sq("SELECT count(*) FROM gas.quarantine_object WHERE operation_id = '" + op + "'")
                + " U=" + sq("SELECT count(*) FROM gas.unresolved_object WHERE operation_id = '" + op + "' AND status = 'OPEN'")
                + " staging=" + stagingPresent(op) + " target=" + p.targetHash(op);
    }

    private boolean stagingPresent(UUID op) throws Exception {
        String name = sq("SELECT staging_name FROM gas.file_operation WHERE operation_id = '" + op + "'");
        return !"none".equals(name) && !"null".equals(name) && Files.exists(p.app.staging.resolve(name));
    }

    private void halt(Launched... ss) {
        for (Launched s : ss) {
            try {
                p.launcher.send(s, "halt");
            } catch (Exception ignored) {
                // already gone
            }
        }
    }

    // ---- (b) blocked I/O ---------------------------------------------------------------------------------------------

    /** (b) W1 blocked inside a write: refusal for the whole stall (C-2). Linux: kernel stall; Windows: Java seam (OD-R5). */
    void caseB() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        if (ProcessOracle.windows()) {
            javaSeamStall("(b)", e, "OD-R5: no Windows real-kernel stall method; LABELLED JAVA-SEAM TEST, the real-kernel claim is not credited");
            return;
        }
        try (StallVolume v = StallVolume.create(p)) {
            e.put("stallVolume", v.describe());
            Launched w1 = v.writer("W1b");
            Launched w2 = v.writer("W2b");
            UUID op = p.received(w1, "case-b");
            p.call(w1, "block DURING_COPY");
            int cmd = p.start(w1, "process " + op);
            p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
            v.suspend();
            p.release(w1, "DURING_COPY");
            String kernel = v.awaitKernelBlocked(w1.pid, 30);
            e.put("kernelBlock", kernel);
            Proof2Runner.Row before = p.row(op);
            List<String> attempts = new ArrayList<>();
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
            while (System.nanoTime() - until < 0) {
                attempts.add(p.call(w2, "process " + op));
                Thread.sleep(2000);
            }
            Proof2Runner.Row during = p.row(op);
            boolean w1Alive = p.launcher.aliveByOs(w1);
            String kernelAfter = v.kernelState(w1.pid);
            v.resume();
            String w1Result = p.await(w1, cmd, T);
            Proof2Runner.Row after = p.row(op);
            String finalTarget = v.targetHash(op);
            e.put("w2DuringStall", attempts);
            e.put("rowBefore", before.toString());
            e.put("rowDuring", during.toString());
            e.put("w1StillBlockedAfterAttempts", kernelAfter);
            e.put("w1", w1Result);
            e.put("rowFinal", after.toString());
            boolean noW2Effect = before.interval().equals(during.interval()) && before.state().equals(during.state())
                    && p.events(op, "EFFECT_OWNER_RECLAIMED%") == 0;
            boolean ok = noW2Effect && "COMPLETED".equals(after.state()) && p.expectedHash("case-b").equals(finalTarget);
            p.record("(b)", kernel == null || !w1Alive ? Outcome.INVALID : ok ? Outcome.PASS : Outcome.FAIL,
                    "LOCAL KERNEL STALL (device-mapper suspend; not NFS): W1 blocked in the kernel (" + kernel + "); W2 attempts "
                            + "during the stall " + attempts.size() + ", all without effect " + noW2Effect + "; W1 after resume "
                            + after.state() + ", bytes " + finalTarget, e);
            halt(w1, w2);
        }
    }

    /** The labelled Java-seam variant: W1 blocked at the DURING_COPY seam; W2 refused throughout; never a kernel claim. */
    private void javaSeamStall(String id, Map<String, Object> e, String label) throws Exception {
        Launched w1 = p.writer("W1" + id.charAt(1) + "j");
        Launched w2 = p.writer("W2" + id.charAt(1) + "j");
        UUID op = p.received(w1, "case-" + id.charAt(1) + "-seam");
        p.call(w1, "block DURING_COPY");
        int cmd = p.start(w1, "process " + op);
        p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        Proof2Runner.Row before = p.row(op);
        List<String> attempts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            attempts.add(p.call(w2, "process " + op));
            Thread.sleep(2000);
        }
        Proof2Runner.Row during = p.row(op);
        p.release(w1, "DURING_COPY");
        String w1Result = p.await(w1, cmd, T);
        boolean noW2Effect = before.interval().equals(during.interval()) && before.state().equals(during.state());
        e.put("label", label);
        e.put("w2DuringSeamBlock", attempts);
        e.put("w1", w1Result);
        e.put("rowFinal", p.row(op).toString());
        p.record(id, Outcome.INCONCLUSIVE, label + ". Java-seam observation: W2 attempts while W1 was blocked " + attempts.size()
                + ", without effect " + noW2Effect + "; W1 then " + p.row(op).state(), e);
        halt(w1, w2);
    }

    // ---- (g) storage completion (local) ------------------------------------------------------------------------------

    /**
     * (g) local volumes: a stalled copy and a stalled rename, each with the writer killed during the stall; late
     * write-back and namespace changes observed after the stall ends; the follower relies on nothing before the
     * writer's exit is confirmed. NFS reconnection is P3/AU-7 (not run).
     * <p>
     * Windows (D4-39 CW-6, GB-IR-06): OD-R5 authorizes a labelled Java seam for Proof 2 (b) ONLY. No authorized Windows
     * real-kernel method exists for the stalled copy and stalled rename, so the real-kernel (g) requirement is recorded
     * NOT RUN. The Java-seam run is kept as a separately identified DIAGNOSTIC of the orchestration (it is not an OD-R5
     * case and earns no credit); an earlier label "OD-R5 by analogy" was an unsupported attribution and is withdrawn.
     */
    void caseG() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        if (ProcessOracle.windows()) {
            // D4-40 FP-07 (D-5): the bounded oplock experiment for the stalled RENAME, under its own labelled case.
            String renameSummary;
            try {
                Path work = Files.createTempDirectory("gateb-d5-oplock");
                WinOplockExperiment.Result x = new WinOplockExperiment(work).run();
                renameSummary = x.witness() ? "real-kernel rename stall WITNESSED" : "witness NOT established " + x.missing();
                p.record("(g) Windows rename oplock experiment (D-5)", x.witness() ? Outcome.PASS : Outcome.INCONCLUSIVE,
                        "BOUNDED D-5 EXPERIMENT (disposable runner; no driver, dependency or privilege): RH oplock holder with a delayed "
                                + "acknowledgment, separate renamer process: " + x.evidence() + (x.missing().isEmpty() ? ""
                                : "; WITNESS INCOMPLETE: " + x.missing()) + "; limitation: the kernel stack is not observable without debug "
                                + "privileges (not authorized)", x.evidence());
            } catch (Exception ex) {
                renameSummary = "experiment INVALID: " + Dispatcher.describe(ex);
                p.record("(g) Windows rename oplock experiment (D-5)", Outcome.INVALID, "harness failure: " + Dispatcher.describe(ex),
                        Map.of("error", Dispatcher.describe(ex)));
            }
            p.record("(g)", Outcome.NOT_RUN, "D4-49D / Part C.7: the Windows Proof 2 (g) real stalled copy is Track P and NOT RUN in "
                    + "hosted formal execution. Windows local real-kernel stalled COPY: NOT RUN (no approved mechanism stalls an "
                    + "in-flight write on local NTFS: a write breaks Read oplocks without acknowledgment, a delayed open is a pre-copy "
                    + "stall, byte-range locks fail rather than stall). Stalled rename: " + renameSummary + " (see the D-5 case). "
                    + "OD-R5 covers Proof 2 (b) only; the requirement is retained, not satisfied. NFS variant deferred (AU-7)",
                    Map.of("requirement", "real local-filesystem stalled copy and rename, retained", "rename", renameSummary));
            javaSeamStall("(g) Java-seam diagnostic", e, "DIAGNOSTIC ONLY, NOT an OD-R5 case and NOT the (g) requirement: Java "
                    + "seam orchestration check on Windows; no kernel storage-completion behaviour is observed or credited");
            return;
        }
        List<String> fails = new ArrayList<>();
        String invalid = null;
        try (StallVolume v = StallVolume.create(p)) {
            e.put("stallVolume", v.describe());
            // g1: stalled copy, writer killed during the stall.
            Launched w1 = v.writer("W1g");
            Launched w2 = v.writer("W2g");
            UUID op = p.received(w1, "case-g1");
            p.call(w1, "block DURING_COPY");
            p.start(w1, "process " + op);
            p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
            v.suspend();
            p.release(w1, "DURING_COPY");
            String k1 = v.awaitKernelBlocked(w1.pid, 30);
            String beforeKill = v.targetHash(op);
            p.launcher.kill(w1);
            var exitDuringStall = p.launcher.confirmExit(w1, Duration.ofSeconds(8));
            String w2DuringStall = p.call(w2, "process " + op);
            Proof2Runner.Row during = p.row(op);
            v.resume();
            var exit = p.launcher.confirmExit(w1, T);
            String lateWriteBack = v.targetHash(op);
            String r = "";
            for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                r = p.call(w2, "process " + op);
                Thread.sleep(500);
            }
            e.put("g1 kernel", k1);
            e.put("g1 target at kill", beforeKill);
            e.put("g1 exit confirmed during the stall", exitDuringStall.orElse("no (process still present)"));
            e.put("g1 W2 during the stall", w2DuringStall);
            e.put("g1 row during", during.toString());
            e.put("g1 exit after resume", exit.orElse("NOT CONFIRMED"));
            e.put("g1 target after resume (late write-back)", lateWriteBack);
            e.put("g1 W2 after", r);
            e.put("g1 final", p.row(op).toString() + " " + v.targetHash(op));
            if (k1 == null || exit.isEmpty()) {
                invalid = "g1: kernel block " + k1 + ", exit " + exit;
            } else {
                if (exitDuringStall.isPresent() || p.events(op, "EFFECT_OWNER_RECLAIMED%") > 1 || !"COMPLETED".equals(p.row(op).state())
                        || !p.expectedHash("case-g1").equals(v.targetHash(op))) {
                    fails.add("g1: " + p.row(op) + " " + v.targetHash(op) + " exit during stall " + exitDuringStall);
                }
                if (during.interval() != null && p.events(op, "EFFECT_OWNER_RECLAIMED%") > 0 && w2DuringStall.contains("COMPLETED")) {
                    fails.add("g1: W2 acted while W1 still existed: " + w2DuringStall);
                }
            }
            // g2: stalled rename (the reclaimer's quarantine move), reclaimer killed during the stall.
            Launched w3 = v.writer("W3g");
            Launched w4 = v.writer("W4g");
            Launched w5 = v.writer("W5g");
            UUID op2 = p.received(w3, "case-g2");
            p.call(w3, "block DURING_COPY");
            p.start(w3, "process " + op2);
            p.launcher.awaitLine(w3.name, Pattern.compile("BLOCKED DURING_COPY op=" + op2), T);
            p.launcher.kill(w3);
            p.launcher.confirmExit(w3, T);
            p.call(w4, "block BEFORE_QUARANTINE_RENAME");
            p.start(w4, "process " + op2);
            p.launcher.awaitLine(w4.name, Pattern.compile("BLOCKED BEFORE_QUARANTINE_RENAME op=" + op2), T);
            v.suspend();
            p.release(w4, "BEFORE_QUARANTINE_RENAME");
            String k2 = v.awaitKernelBlocked(w4.pid, 30);
            p.launcher.kill(w4);
            var w4ExitDuring = p.launcher.confirmExit(w4, Duration.ofSeconds(8));
            String w5During = p.call(w5, "process " + op2);
            v.resume();
            var w4Exit = p.launcher.confirmExit(w4, T);
            String q = sq("SELECT string_agg(state || ':' || source_path || '->' || quarantine_path, ',') FROM gas.quarantine_object WHERE operation_id = '" + op2 + "'");
            String r2 = "";
            for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op2).state()); i++) {
                r2 = p.call(w5, "process " + op2);
                Thread.sleep(500);
            }
            String q2 = sq("SELECT string_agg(state, ',') FROM gas.quarantine_object WHERE operation_id = '" + op2 + "'");
            e.put("g2 kernel (rename)", k2);
            e.put("g2 exit confirmed during the stall", w4ExitDuring.orElse("no (process still present)"));
            e.put("g2 W5 during the stall", w5During);
            e.put("g2 namespace after resume (quarantine records)", q);
            e.put("g2 W5 after", r2);
            e.put("g2 final", p.row(op2).toString() + " quarantine " + q2);
            if (k2 == null || w4Exit.isEmpty()) {
                invalid = (invalid == null ? "" : invalid + "; ") + "g2: kernel block " + k2 + ", exit " + w4Exit;
            } else if (w4ExitDuring.isPresent() || !"COMPLETED".equals(p.row(op2).state()) || q2.contains("INTENDED")
                    || !p.expectedHash("case-g2").equals(v.targetHash(op2))) {
                fails.add("g2: " + p.row(op2) + " quarantine " + q2);
            }
            halt(w2, w5);
        }
        p.record("(g)", invalid != null ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                "LOCAL KERNEL STALL (device-mapper suspend; NFS reconnection deferred, AU-7): stalled copy and stalled rename, "
                        + "writer killed during each stall; the killed process persisted until the stall ended and the follower "
                        + "acted only after its exit was confirmed; late write-back observed; one verified result each"
                        + (invalid != null ? "; INVALID: " + invalid : "") + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }

    /**
     * A device-mapper linear device over a loop file, formatted ext4 and mounted as a second Storage Volume, made the
     * ingestion volume while it exists. {@code suspend} freezes it (writes and renames then block in the kernel).
     */
    static final class StallVolume implements AutoCloseable {
        private final Proof2Runner p;
        private final String name;
        private final Path image;
        private final Path mount;
        private String loop;
        private final UUID volumeId;
        private final UUID previousIngestion;
        private CoreServices core;
        private boolean suspended;

        private StallVolume(Proof2Runner p, String name, Path image, Path mount, UUID volumeId, UUID previousIngestion) {
            this.p = p;
            this.name = name;
            this.image = image;
            this.mount = mount;
            this.volumeId = volumeId;
            this.previousIngestion = previousIngestion;
        }

        static StallVolume create(Proof2Runner p) throws Exception {
            String n = "gateb-stall-" + UUID.randomUUID().toString().substring(0, 8);
            Path dir = Files.createTempDirectory("gateb-stall");
            Path image = dir.resolve("stall.img");
            Path mount = Files.createDirectories(dir.resolve("volume"));
            Launcher.runChecked(List.of("truncate", "-s", "96M", image.toString()));
            String loop = Launcher.runChecked(List.of("sudo", "-n", "losetup", "--find", "--show", image.toString())).strip();
            String sectors = Launcher.runChecked(List.of("sudo", "-n", "blockdev", "--getsz", loop)).strip();
            Launcher.runChecked(List.of("sudo", "-n", "dmsetup", "create", n, "--table", "0 " + sectors + " linear " + loop + " 0"));
            Launcher.runChecked(List.of("sudo", "-n", "mkfs.ext4", "-q", "/dev/mapper/" + n));
            Launcher.runChecked(List.of("sudo", "-n", "mount", "/dev/mapper/" + n, mount.toString()));
            Launcher.runChecked(List.of("sudo", "-n", "chown", System.getProperty("user.name"), mount.toString()));
            UUID previous = UUID.fromString(sqStatic(p, "SELECT ingestion_volume_id FROM gas.archive_instance"));
            CoreServices core = CoreServices.create(p.app.ds, new VolumeRoots(Map.of(previous, p.app.volumeRoot)), Clock.systemUTC(),
                    new PasswordHasher(4), p.app.settings(), p.app.faults);
            UUID id = core.volumes().register(Actor.commandLine(), "Stall " + n, "stall", null, false).volumeId();
            core = CoreServices.create(p.app.ds, new VolumeRoots(Map.of(previous, p.app.volumeRoot, id, mount)), Clock.systemUTC(),
                    new PasswordHasher(4), p.app.settings(), p.app.faults);
            core.preservation().volumes().initializeVolume(Actor.commandLine(), id);
            long version = core.archives().view(p.app.admin).version();
            core.preservation().volumes().setIngestionVolume(p.app.admin, version, id, null);
            StallVolume v = new StallVolume(p, n, image, mount, id, previous);
            v.loop = loop;
            v.core = core;
            return v;
        }

        /** size:sha256-prefix of the operation's target on the stall volume, as Proof2Runner.targetHash. */
        String targetHash(UUID op) throws Exception {
            String rel = sqStatic(p, "SELECT target_path FROM gas.file_operation WHERE operation_id = '" + op + "'");
            if (rel == null) {
                return "no target";
            }
            Path f = mount.resolve(rel);
            if (!Files.exists(f)) {
                return "absent";
            }
            byte[] b = Files.readAllBytes(f);
            return b.length + ":" + java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(b)).substring(0, 16);
        }

        String describe() {
            return "dm " + name + " over " + loop + " (" + image + "), ext4 mounted at " + mount + ", volume " + volumeId;
        }

        Launched writer(String label) throws Exception {
            return p.writer(label, Map.of("GATEB_VOLUME_ID", volumeId.toString(), "GATEB_VOLUME_ROOT", mount.toString()));
        }

        void suspend() throws Exception {
            Launcher.runChecked(List.of("sudo", "-n", "dmsetup", "suspend", name));
            suspended = true;
        }

        void resume() throws Exception {
            Launcher.runChecked(List.of("sudo", "-n", "dmsetup", "resume", name));
            suspended = false;
        }

        /** "tid state wchan" of each thread in state D, or empty. */
        String kernelState(long pid) {
            StringBuilder b = new StringBuilder();
            try (var tasks = Files.list(Path.of("/proc/" + pid + "/task"))) {
                for (Path t : tasks.toList()) {
                    String stat = Files.readString(t.resolve("stat"));
                    String state = stat.substring(stat.lastIndexOf(')') + 2, stat.lastIndexOf(')') + 3);
                    if ("D".equals(state)) {
                        String wchan = Files.exists(t.resolve("wchan")) ? Files.readString(t.resolve("wchan")).strip() : "?";
                        b.append(t.getFileName()).append(" D ").append(wchan).append("; ");
                    }
                }
            } catch (Exception e) {
                return "";
            }
            return b.toString();
        }

        String awaitKernelBlocked(long pid, int seconds) throws Exception {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (System.nanoTime() - deadline < 0) {
                String k = kernelState(pid);
                if (!k.isEmpty()) {
                    return k;
                }
                Thread.sleep(100);
            }
            return null;
        }

        @Override
        public void close() {
            try {
                if (suspended) {
                    resume();
                }
                long version = core.archives().view(p.app.admin).version();
                core.preservation().volumes().setIngestionVolume(p.app.admin, version, previousIngestion, null);
            } catch (Exception e) {
                System.err.println("stall volume: restore of the ingestion volume failed: " + e.getMessage());
            }
            for (List<String> cmd : List.of(List.of("sudo", "-n", "umount", "-l", mount.toString()),
                    List.of("sudo", "-n", "dmsetup", "remove", "--force", name), List.of("sudo", "-n", "losetup", "-d", String.valueOf(loop)))) {
                try {
                    Launcher.runChecked(cmd);
                } catch (Exception e) {
                    System.err.println("stall volume cleanup " + cmd + ": " + e.getMessage());
                }
            }
        }

        private static String sqStatic(Proof2Runner p, String sql) throws SQLException {
            try (Connection c = p.w.superConnection(p.w.database()); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    // ---- (e) receiving -----------------------------------------------------------------------------------------------

    /**
     * (e) Receiving (M1): renewal loss with a live receiver; timeout ABANDONED; the external cleanup attempt while the
     * receiver may write; then the receiver closes (e1) or exits (e2), followed by safe cleanup; an actively renewing
     * slow upload is unchanged (e3). Fixture: the lease of e1/e2 is aged by the harness; their receivers renew nothing.
     */
    void caseE() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        Map<String, String> noRenew = Map.of("GATEB_NO_RENEWAL", "1", "GATEB_RECEIVING_TIMEOUT_SECONDS", "60");
        Launched rec = p.writer("Rcv", Map.of("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"));
        // e3 starts first: an actively renewing slow upload held across more than the receiving timeout.
        Launched w3 = p.writer("W3e", Map.of("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"));
        int c3 = p.start(w3, "receive-hold e3 64 BE3 full");
        UUID o3 = opByKey("e3");
        long e3Start = System.nanoTime();
        for (String variant : List.of("e1 receiver closes", "e2 receiver exits")) {
            String key = variant.substring(0, 2);
            Launched w1 = p.writer("W1" + key, noRenew);
            int c1 = p.start(w1, "receive-hold " + key + " 64 B" + key);
            UUID op = opByKey(key);
            sx("UPDATE gas.file_operation SET receiver_alive_at = clock_timestamp() - interval '10 minutes', "
                    + "last_progress_at = clock_timestamp() - interval '10 minutes' WHERE operation_id = '" + op + "'");
            String r1 = p.call(rec, "recover");
            String s1 = snapshot(op);
            boolean stagingKept = stagingPresent(op);
            String receiverResult;
            String r2 = "";
            if (key.equals("e1")) {
                Files.writeString(p.launcher.work().resolve(w1.name + ".release-B" + key), "release");
                receiverResult = p.await(w1, c1, T);
                Thread.sleep(500);
            } else {
                p.launcher.kill(w1);
                receiverResult = "killed; exit " + p.launcher.confirmExit(w1, T).orElse("NOT CONFIRMED");
                r2 = p.call(rec, "recover");
            }
            String s2 = snapshot(op);
            String fileId = sq("SELECT coalesce(file_id::text, 'none') FROM gas.file_operation WHERE operation_id = '" + op + "'");
            e.put(variant, Map.of("recover", r1, "afterAbandon", s1, "stagingKeptWhileReceiverMayWrite", stagingKept,
                    "receiver", receiverResult, "secondRecover", r2, "final", s2, "file", fileId));
            boolean ok = s1.startsWith("ABANDONED") && stagingKept && !stagingPresent(op) && !s2.startsWith("STAGED") && "none".equals(fileId);
            if (!ok) {
                fails.add(variant + ": after abandon " + s1 + " staging kept " + stagingKept + "; final " + s2 + " file " + fileId);
            }
            if (key.equals("e1")) {
                halt(w1);
            }
        }
        // e3: wait until the slow upload has outlived the receiving timeout, run recovery, then complete it.
        long waited = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - e3Start);
        if (waited < 75) {
            Thread.sleep((75 - waited) * 1000);
        }
        String r3 = p.call(rec, "recover");
        String s3 = sq("SELECT state FROM gas.file_operation WHERE operation_id = '" + o3 + "'");
        Files.writeString(p.launcher.work().resolve(w3.name + ".release-BE3"), "release");
        String w3Result = p.await(w3, c3, T);
        e.put("e3 slow renewing upload", Map.of("recoverAfter75s", r3, "stateThen", s3, "receiver", w3Result));
        if (!"RECEIVING".equals(s3) || !w3Result.contains("state=STAGED")) {
            fails.add("e3: an actively renewing slow upload changed: " + s3 + " / " + w3Result);
        }
        halt(w3, rec);
        p.record("(e)", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, "renewal loss with a live receiver -> ABANDONED, staging "
                + "kept while the receiver may write, then the receiver's own cleanup (e1) or recovery's after its confirmed exit "
                + "(e2); no STAGED and no File; actively renewing slow upload unchanged (e3)" + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }

    // ---- (l) O-row lock classes -------------------------------------------------------------------------------------

    /** (l) Renewal, stale CAS, notes and token transactions concurrently with token-owned EDTs: zero 40P01. */
    void caseL() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = p.writer("W1l", Map.of("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"));
        Launched w2 = p.writer("W2l", Map.of("GATEB_RECEIVING_TIMEOUT_SECONDS", "60"));
        UUID a = p.received(w1, "case-l-a");
        UUID b = p.received(w1, "case-l-b");
        UUID d = p.received(w1, "case-l-d");
        p.call(w1, "reclaim-hold " + a);
        p.call(w1, "reclaim-hold " + b);
        int rc = p.start(w1, "receive-hold case-l-r 64 BLR");
        UUID r = opByKey("case-l-r");
        List<Integer> pending1 = new ArrayList<>();
        List<Integer> pending2 = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            pending1.add(p.start(w1, "edt 10000 " + b + "," + a + " - go #" + i));
            pending1.add(p.start(w1, "edt 10000 " + a + "," + r + " - go #" + i));
            pending1.add(p.start(w1, "note " + a + " #" + i));
            pending1.add(p.start(w1, "note " + r + " #" + i));
            pending1.add(p.start(w1, (i % 2 == 0 ? "reclaim-hold " : "edt 10000 ") + d + (i % 2 == 0 ? " #" + i : " - go #" + i)));
            pending2.add(p.start(w2, "recover #" + i));
        }
        List<String> results = new ArrayList<>();
        for (int n : pending1) {
            results.add(p.await(w1, n, T));
        }
        for (int n : pending2) {
            results.add(p.await(w2, n, T));
        }
        Files.writeString(p.launcher.work().resolve(w1.name + ".release-BLR"), "release");
        results.add(p.await(w1, rc, T));
        p.call(w1, "release-held");
        long deadlocks = results.stream().filter(x -> x.contains("40P01")).count();
        Map<String, Long> kinds = new LinkedHashMap<>();
        for (String x : results) {
            String k = x.startsWith("FAILED") ? x.replaceAll("^(FAILED sqlstate=\\S+).*", "$1") : x.split(" ")[0];
            kinds.merge(k, 1L, Long::sum);
        }
        List<String> unexpected = results.stream().filter(x -> x.startsWith("ERROR") || (x.startsWith("FAILED") && !x.contains("55P03"))).toList();
        e.put("resultKinds", kinds);
        e.put("unexpected", unexpected.size() > 20 ? unexpected.subList(0, 20) : unexpected);
        p.record("(l)", deadlocks == 0 && unexpected.isEmpty() ? Outcome.PASS : Outcome.FAIL, "25 rounds of concurrent EDTs (both "
                + "discovery orders, including a receiving operation), terminal notes, renewals of the receiving operation, "
                + "stale-CAS recovery passes and token transactions; no retries; 40P01: " + deadlocks + "; outcome kinds " + kinds
                + (unexpected.isEmpty() ? "" : "; unexpected " + unexpected.size()), e);
        halt(w1, w2);
    }

    // ---- (m) cancellation finalization -------------------------------------------------------------------------------

    /**
     * (m) performCancel against a live owner whose advisory backend was terminated, for each branch: refused with no Q,
     * U, claim or staging change until the interval is held; then finalized with every step an EDT. Fixture: the
     * operation is set BLOCKED by the harness (the performCancel precondition); for the ABSENT branch the partial copy is
     * removed by the harness.
     */
    void caseM() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> reached = new ArrayList<>();
        for (String branch : List.of("UNVERIFIED", "ABSENT", "CANCELLED_COPY")) {
            Launched w1 = p.writer("W1m" + branch.charAt(0));
            Path tl = p.launcher.work().resolve("W2m" + branch.charAt(0) + ".timeline");
            Launched w2 = p.writer("W2m" + branch.charAt(0), merge(Map.of("GATEB_TIMELINE", tl.toString()), adminActor()));
            UUID op = p.received(w1, "case-m-" + branch);
            String point = branch.equals("CANCELLED_COPY") ? "BEFORE_PROTECT" : "DURING_COPY";
            p.call(w1, "block " + point);
            p.start(w1, "process " + op);
            p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED " + point + " op=" + op), T);
            sx("UPDATE gas.file_operation SET state = 'BLOCKED', blocked_reason = 'STATE_UNKNOWN', message = 'Gate B fixture: blocked for cancellation' WHERE operation_id = '" + op + "'");
            if (branch.equals("ABSENT")) {
                String rel = sq("SELECT target_path FROM gas.file_operation WHERE operation_id = '" + op + "'");
                Files.deleteIfExists(p.app.volumeRoot.resolve(rel));
            } else if (branch.equals("UNVERIFIED")) {
                FoRunner.foreignObjectAtTarget(p.w, p.app, op); // not shown to be the operation's copy
            }
            for (int pid : p.advisoryBackends(w1)) {
                p.adminTerminate(pid);
            }
            String s0 = snapshot(op);
            String refused = p.call(w2, "perform-cancel " + op);
            String s1 = snapshot(op);
            p.launcher.kill(w1);
            var exit = p.launcher.confirmExit(w1, T);
            String done = p.call(w2, "perform-cancel " + op);
            String s2 = snapshot(op);
            String message = sq("SELECT message FROM gas.file_operation WHERE operation_id = '" + op + "'");
            halt(w2);
            Thread.sleep(500);
            FoAnalyzer.Verdict v = FoAnalyzer.evaluate(Files.readAllLines(tl, StandardCharsets.UTF_8));
            p.ctx.cases().emit("Proof 2", "(m)", branch + "-W2-timeline", tl);
            String qStates = sq("SELECT coalesce(string_agg(state, ','), '') FROM gas.quarantine_object WHERE operation_id = '" + op + "'");
            String got = s2.contains(" U=1") ? "UNVERIFIED" : qStates.contains("QUARANTINED") ? "CANCELLED_COPY" : "ABSENT";
            reached.add(branch + "->" + got);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("before", s0);
            m.put("whileOwnerLives", refused);
            m.put("afterRefusal", s1);
            m.put("w1Exit", exit.orElse("NOT CONFIRMED"));
            m.put("finalized", done);
            m.put("after", s2);
            m.put("message", message);
            m.put("quarantine", qStates);
            m.put("edts", v.edts());
            m.put("violations", v.violations());
            m.put("unclassified", v.unclassified().size());
            e.put(branch, m);
            if (!refused.contains("pending") || !s0.equals(s1)) {
                fails.add(branch + ": not refused without change while the owner lived (" + refused + "; " + s0 + " -> " + s1 + ")");
            }
            if (!done.contains("performed=true") || !v.violations().isEmpty() || !v.unclassified().isEmpty()) {
                fails.add(branch + ": finalization " + done + ", violations " + v.violations() + ", unclassified " + v.unclassified().size());
            }
        }
        boolean allReached = reached.stream().allMatch(x -> x.split("->")[0].equals(x.split("->")[1]));
        p.record("(m)", !fails.isEmpty() ? Outcome.FAIL : allReached ? Outcome.PASS : Outcome.INVALID,
                "branches (requested->reached) " + reached + "; each refused with no Q/U/claim/staging change while the live owner held "
                        + "the interval (its advisory backend terminated), then finalized after its confirmed exit with every "
                        + "O-writing step an EDT" + (fails.isEmpty() ? "" : "; FAILURES: " + fails)
                        + (allReached ? "" : "; a branch was not reached (INVALID per plan)"), e);
    }

    // ---- (p) census unavailable -------------------------------------------------------------------------------------

    /** (p) pg_stat_activity unreadable by the runtime role: no effect on reclaim authority; nothing inferred or terminated. */
    void caseP() throws Exception {
        backendIdentityProbe();
        Map<String, Object> e = new LinkedHashMap<>();
        Launched w1 = p.writer("W1p");
        Launched w2 = p.writer("W2p");
        UUID op = p.received(w1, "case-p");
        p.call(w1, "block DURING_COPY");
        p.start(w1, "process " + op);
        p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
        String census;
        String whileAlive;
        String after = "";
        Proof2Runner.Row during;
        sx("REVOKE SELECT ON pg_catalog.pg_stat_activity FROM PUBLIC");
        try {
            // A plain runtime connection (the harness's recording connect reads pg_stat_activity itself).
            try (Connection rt = p.w.dataSource(p.w.runtime()).getConnection()) {
                census = VrRunner.attempt(rt, "SELECT count(*) FROM pg_stat_activity").toString();
            }
            whileAlive = p.call(w2, "process " + op);
            during = p.row(op);
            p.launcher.kill(w1);
            e.put("w1Exit", p.launcher.confirmExit(w1, T).orElse("NOT CONFIRMED"));
            for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                after = p.call(w2, "process " + op);
                Thread.sleep(500);
            }
        } finally {
            sx("GRANT SELECT ON pg_catalog.pg_stat_activity TO PUBLIC");
        }
        Proof2Runner.Row fin = p.row(op);
        e.put("censusProbe", census);
        e.put("w2WhileW1Alive", whileAlive);
        e.put("rowWhileW1Alive", during.toString());
        e.put("w2AfterExit", after);
        e.put("final", fin.toString() + " " + p.targetHash(op));
        boolean established = census.contains("ok=false");
        boolean refusedAlive = p.events(op, "EFFECT_OWNER_RECLAIMED%") == 0 || !"COMPLETED".equals(during.state());
        boolean ok = refusedAlive && "COMPLETED".equals(fin.state()) && p.expectedHash("case-p").equals(p.targetHash(op));
        p.record("(p)", !established ? Outcome.INVALID : ok ? Outcome.PASS : Outcome.FAIL, "pg_stat_activity unreadable by the "
                + "runtime role (" + census + "): while W1 lived W2 " + whileAlive + "; after W1's confirmed exit " + fin.state()
                + " with verified bytes " + ok + ". Rows-hidden variant: the \"(p) backend identity\" probe (an other-role backend whose start "
                + "the runtime cannot see is never taken for the recorded own backend); the reclaim authority never reads the census", e);
        halt(w2);
    }

    private static String one(Connection c, String sql) throws java.sql.SQLException {
        try (var st = c.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    /**
     * D4-39 CW-4 (GB-IR-04): the runtime's T-2 backend identity through the per-backend statistics functions, checked on
     * real backends of this PostgreSQL version, with the census readable and then unreadable. Discriminating cases:
     * the own backend; a live same-role backend with its true start (present), another start (a replacement: absent)
     * and an unrecorded start (fail-closed present); a live backend of ANOTHER role, whose start the runtime cannot
     * see (the hidden-row condition: never mistaken for the recorded own backend); a closed backend (absent, from a
     * fresh snapshot). Also: function and census agree on the own start; the runtime role holds no statistics,
     * signalling or superuser authority.
     */
    void backendIdentityProbe() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        org.genealogyarchive.data.EffectOwnerTokens tokens = p.app.tokens();
        String startUs = "floor(extract(epoch FROM pg_stat_get_backend_start(i)) * 1000000)::bigint";
        String ownFn = "SELECT (SELECT " + startUs + " FROM pg_stat_get_backend_idset() AS i WHERE pg_stat_get_backend_pid(i) = pg_backend_pid())::text";
        try (Connection rt = p.w.dataSource(p.w.runtime()).getConnection();
             Connection rtLive = p.w.dataSource(p.w.runtime()).getConnection();
             Connection other = p.w.dataSource(p.w.runtime2()).getConnection()) {
            e.put("serverVersion", one(rt, "SHOW server_version"));
            e.put("runtimeAuthority", one(rt, "SELECT 'read_all_stats=' || pg_has_role(current_user, 'pg_read_all_stats', 'MEMBER') "
                    + "|| ' signal_backend=' || pg_has_role(current_user, 'pg_signal_backend', 'MEMBER') "
                    + "|| ' superuser=' || (SELECT rolsuper FROM pg_roles WHERE rolname = current_user)"));
            if (!String.valueOf(e.get("runtimeAuthority")).equals("read_all_stats=false signal_backend=false superuser=false")) {
                fails.add("runtime role authority is broader than expected: " + e.get("runtimeAuthority"));
            }
            String agree = one(rt, "SELECT (" + ownFn + ") = (SELECT floor(extract(epoch FROM backend_start) * 1000000)::bigint::text "
                    + "FROM pg_stat_activity WHERE pid = pg_backend_pid())");
            e.put("functionEqualsCensusOwnStart", agree);
            if (!"t".equals(agree)) {
                fails.add("function-derived own start differs from the census: " + agree);
            }
            int livePid = Integer.parseInt(one(rtLive, "SELECT pg_backend_pid()"));
            String liveStart = one(rtLive, ownFn);
            int otherPid = Integer.parseInt(one(other, "SELECT pg_backend_pid()"));
            String otherStart = one(other, ownFn);
            String otherSeenByRuntime = one(rt, "SELECT coalesce((SELECT " + startUs + "::text FROM pg_stat_get_backend_idset() AS i "
                    + "WHERE pg_stat_get_backend_pid(i) = " + otherPid + "), 'NULL')");
            e.put("otherRoleStartAsSeenByRuntime", otherSeenByRuntime);
            for (String phase : List.of("census readable", "census unreadable")) {
                if (phase.equals("census unreadable")) {
                    sx("REVOKE SELECT ON pg_catalog.pg_stat_activity FROM PUBLIC");
                }
                try {
                    Map<String, Object> r = new LinkedHashMap<>();
                    var own = tokens.ownBackend();
                    r.put("ownBackend", own.toString());
                    if (own.backendStart() == null) {
                        fails.add(phase + ": own backend start not recorded");
                    }
                    check(r, fails, phase, "live same-role, true start", tokens.backendPresent(
                            new org.genealogyarchive.data.EffectOwnerTokens.Backend(livePid, liveStart)), true);
                    check(r, fails, phase, "live same-role, other start (replacement)", tokens.backendPresent(
                            new org.genealogyarchive.data.EffectOwnerTokens.Backend(livePid, Long.toString(Long.parseLong(liveStart) - 1))), false);
                    check(r, fails, phase, "live same-role, start unrecorded (fail closed)", tokens.backendPresent(
                            new org.genealogyarchive.data.EffectOwnerTokens.Backend(livePid, null)), true);
                    check(r, fails, phase, "live OTHER-role backend with its true start (row hidden from the runtime)",
                            tokens.backendPresent(new org.genealogyarchive.data.EffectOwnerTokens.Backend(otherPid, otherStart)), false);
                    if (phase.equals("census unreadable")) {
                        r.put("censusProbe", VrRunner.attempt(rt, "SELECT count(*) FROM pg_stat_activity").toString());
                        // D4-40 FP-05: the exact recorded backend, observed by a FRESH, independent observer backend while it
                        // lives (present) and after it has ended (absent), with the census unreadable throughout.
                        var recorded = new org.genealogyarchive.data.EffectOwnerTokens.Backend(livePid, liveStart);
                        var alive = tokens.observeBackend(recorded);
                        r.put("exact backend while alive", alive.toString());
                        if (alive.classification() != org.genealogyarchive.data.EffectOwnerTokens.BackendObservation.PRESENT) {
                            fails.add(phase + ": the live recorded backend was not observed PRESENT: " + alive);
                        }
                        if (alive.observerPid() == livePid) {
                            fails.add(phase + ": the observation ran on the recorded backend itself (not independent): " + alive);
                        }
                        rtLive.close();
                        var gone = alive;
                        List<String> sequence = new ArrayList<>();
                        for (int i = 0; i < 100 && gone.classification() != org.genealogyarchive.data.EffectOwnerTokens.BackendObservation.ABSENT; i++) {
                            Thread.sleep(100);
                            gone = tokens.observeBackend(recorded);
                            sequence.add(gone.classification() + "@observer" + gone.observerPid());
                        }
                        r.put("exact backend after its connection closed", gone.toString());
                        r.put("observation sequence after close", sequence);
                        if (gone.classification() != org.genealogyarchive.data.EffectOwnerTokens.BackendObservation.ABSENT) {
                            fails.add(phase + ": the closed recorded backend was not observed ABSENT within 10 s: " + gone);
                        }
                        if (!gone.matching().isEmpty() && gone.matching().get(0)[0] != null && gone.matching().get(0)[0].equals(liveStart)) {
                            fails.add(phase + ": ABSENT although a backend with the recorded start was listed: " + gone);
                        }
                    }
                    e.put(phase, r);
                } finally {
                    if (phase.equals("census unreadable")) {
                        sx("GRANT SELECT ON pg_catalog.pg_stat_activity TO PUBLIC");
                    }
                }
            }
            // D4-40 FP-05 query-failure control: with the statistics function unavailable to the runtime role, the
            // observation must fail visibly (propagate), never read as absence. Restored at once.
            String failure;
            sx("REVOKE EXECUTE ON FUNCTION pg_catalog.pg_stat_get_backend_idset() FROM PUBLIC");
            try {
                var unexpected = tokens.observeBackend(new org.genealogyarchive.data.EffectOwnerTokens.Backend(otherPid, otherStart));
                failure = "NO ERROR: " + unexpected;
                fails.add("query-failure control: the observation did not fail with the statistics function revoked: " + unexpected);
            } catch (RuntimeException ex) {
                failure = "propagated " + ex.getClass().getSimpleName() + " (" + String.valueOf(EffectOwnerTokensSqlState.of(ex)) + ")";
            } finally {
                sx("GRANT EXECUTE ON FUNCTION pg_catalog.pg_stat_get_backend_idset() TO PUBLIC");
            }
            e.put("query-failure control (pg_stat_get_backend_idset revoked)", failure);
            // Restored: a normal observation works again (the control did not leave the role broken).
            e.put("after restore", tokens.observeBackend(new org.genealogyarchive.data.EffectOwnerTokens.Backend(otherPid, otherStart)).toString());
        }
        p.record("(p) backend identity", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, "CW-4/D4-40 FP-05 T-2 identity through "
                + "pg_stat_get_backend_* (no census): " + e + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }

    /** The SQLSTATE of a propagated observation failure (attribution only). */
    static final class EffectOwnerTokensSqlState {
        static String of(Throwable e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                if (t instanceof java.sql.SQLException s && s.getSQLState() != null) {
                    return s.getSQLState();
                }
            }
            return null;
        }
    }

    private static void check(Map<String, Object> r, List<String> fails, String phase, String what, boolean got, boolean expected) {
        r.put(what, got);
        if (got != expected) {
            fails.add(phase + ": " + what + " -> present=" + got + ", expected " + expected);
        }
    }

    // ---- (f) process identity across accounts -------------------------------------------------------------------------

    /**
     * (f) E-1 inside the token flow with the owner and the follower under different accounts (Linux: the service user,
     * root and the harness account; Windows: two virtual service accounts and the administrative harness account),
     * plus the same-account baseline, a simulated PID reuse (a token naming a live unrelated process with another start
     * instant) and the start instant after its timestamptz round trip. The owner holds an interval (T-1, database only);
     * the follower's T-6 must be refused while the owner lives and succeed after its confirmed exit. A reclaim while the
     * owner lives is a FAIL (unsafe E-1), recorded with its classification.
     */
    /**
     * D4-42 Decision 2 (GAS-P4-021): ADR-0010 protected-placement controls, Windows only. Two subjects, one under each
     * ADR-0010 service identity and live together, apply the product's staging rule ({@code StagingArea.verify}) in their
     * own accounts. Positive controls (must be admitted): the scratch installation's installer-shaped staging, and a second
     * directory of the same shape. Negative controls in the same protected root (must be refused by both identities): a
     * directory owned by an untrusted principal (BUILTIN\Users), a broad grant (Users modify), mutation rights only
     * (Authenticated Users WRITE_DAC), a reparse point (a junction to the admitted staging), and a substitution (the
     * admitted second directory renamed away and replaced at the same path by a new directory carrying a Users grant).
     * Real OS objects and descriptors; no synthetic seam.
     */
    void casePlacement() throws Exception {
        String caseId = "(f) ADR-0010 placement controls";
        if (!ProcessOracle.windows()) {
            p.record(caseId, Outcome.NOT_RUN, "not applicable on Linux (Windows ADR-0010 placement controls)", Map.of());
            return;
        }
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        HostSetup host = new HostSetup();
        String cp = host.appClasspath();
        Path work = host.workDirectory();
        String winsw = System.getenv("GATEB_WINSW");
        Launcher l = new Launcher(work, null, winsw == null ? null : Path.of(winsw));
        List<Launched> launched = new ArrayList<>();
        Path junction = null;
        try {
            Path admitted = p.app.staging;
            Path second = host.windowsDirectory("second", "M", "M");
            Map<String, Path> negatives = new LinkedHashMap<>();
            Path owner = host.windowsDirectory("neg-owner", "M", "M");
            Launcher.runChecked(List.of("icacls", owner.toString(), "/setowner", "*S-1-5-32-545"));
            negatives.put("untrusted owner (BUILTIN\\Users)", owner);
            Path broad = host.windowsDirectory("neg-broad", "M", "M");
            Launcher.runChecked(List.of("icacls", broad.toString(), "/grant", "*S-1-5-32-545:(OI)(CI)M"));
            negatives.put("broad grant (Users modify)", broad);
            Path dac = host.windowsDirectory("neg-writedac", "M", "M");
            Launcher.runChecked(List.of("icacls", dac.toString(), "/grant", "*S-1-5-11:(WDAC)"));
            negatives.put("mutation rights only (Authenticated Users WRITE_DAC)", dac);
            junction = host.windowsRoot().resolve("neg-junction");
            host.adminLink(junction, admitted, true);
            negatives.put("reparse point (junction to the admitted staging)", junction);
            Map<String, Object> placement = new LinkedHashMap<>();
            for (Path d : List.of(admitted, admitted.getParent(), host.windowsRoot(), host.windowsRoot().getParent())) {
                placement.put(d.toString(), host.describePermissions(d));
            }
            e.put("placement (icacls)", placement);

            Map<String, String> env = new LinkedHashMap<>();
            env.put("GATEB_DB_URL", p.w.jdbcUrl(p.w.database()));
            env.put("GATEB_DB_USER", p.w.runtime().name());
            env.put("GATEB_DB_PASSWORD", p.w.runtime().password());
            env.put("GATEB_INSTALLATION_ID", p.w.seed().installationId().toString());
            env.put("GATEB_HOST_ID", p.w.seed().hostId());
            env.put("GATEB_VOLUME_ID", p.app.volumeId.toString());
            env.put("GATEB_VOLUME_ROOT", p.app.volumeRoot.toString());
            env.put("GATEB_STAGING", p.app.staging.toString());
            env.put("GATEB_CACHE", p.app.cache.toString());
            env.put("GATEB_ACTOR_ID", p.app.editor.userId().toString());
            env.put("GATEB_ACTOR_NAME", p.app.editor.label());
            env.put("GATEB_IDENTITY", gateb.app.IdentityMode.ADOPTED);
            Launched web = l.launchApp("PCweb", Account.windowsWeb(), env, cp);
            launched.add(web);
            Launched worker = l.launchApp("PCworker", Account.windowsWorker(), env, cp);
            launched.add(worker);
            e.put("subjects", web + ", " + worker + " (live together)");

            Map<String, Object> decisions = new LinkedHashMap<>();
            for (Launched s : List.of(web, worker)) {
                Map<String, String> d = new LinkedHashMap<>();
                for (Path a : List.of(admitted, second)) {
                    String r = l.appCommand(s, "staging-verify " + a, T);
                    d.put("positive " + a, r);
                    if (!r.startsWith("ADMITTED")) {
                        fails.add(s.account.name() + " did not admit the installer-shaped " + a + ": " + r);
                    }
                }
                for (Map.Entry<String, Path> n : negatives.entrySet()) {
                    String r = l.appCommand(s, "staging-verify " + n.getValue(), T);
                    d.put(n.getKey(), r);
                    if (!r.startsWith("REFUSED")) {
                        fails.add(s.account.name() + " did not refuse " + n.getKey() + ": " + r);
                    }
                }
                decisions.put(s.account.name(), d);
            }
            // Substitution after admission: the admitted second directory is renamed away and a new directory is created at
            // the same path with a Users grant; the next decision must follow the replacement's own descriptor.
            Files.move(second, second.resolveSibling(second.getFileName() + ".admitted-original"));
            Files.createDirectory(second);
            Launcher.runChecked(List.of("icacls", second.toString(), "/grant", "*S-1-5-32-545:(OI)(CI)M"));
            for (Launched s : List.of(web, worker)) {
                String r = l.appCommand(s, "staging-verify " + second, T);
                @SuppressWarnings("unchecked")
                Map<String, String> d = (Map<String, String>) decisions.get(s.account.name());
                d.put("substitution (admitted directory replaced at the same path)", r);
                if (!r.startsWith("REFUSED")) {
                    fails.add(s.account.name() + " did not refuse the substituted " + second + ": " + r);
                }
            }
            e.put("decisions", decisions);
        } finally {
            for (Launched s : launched) {
                try {
                    if (l.aliveByOs(s)) {
                        l.kill(s);
                    }
                    l.confirmExit(s, T);
                } catch (Exception ignored) {
                    // cleanup
                }
                l.uninstall(s);
            }
            if (junction != null) {
                Files.deleteIfExists(junction);
            }
            host.cleanup();
        }
        e.put("serviceLifecycle", Launcher.serviceLifecycle());
        p.record(caseId, fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, "both ADR-0010 identities, live together, admitted the "
                + "installer-shaped placements and refused untrusted owner, broad grant, WRITE_DAC-only mutation rights, junction "
                + "and substitution" + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }

    void caseF() throws Exception {
        // D4-40 FP-02: the ADOPTED OS-native mechanism (D-1). The baseline's adverse (f) history (SD-11/13, sd-15) is
        // preserved in the archived evidence and is not re-run: it is not a selected mechanism.
        caseFAdopted();
    }

    /** A reclaim result of {@code call} ("reclaim HELD interval=…") or {@code appCommand} ("HELD interval=…"). */
    static boolean reclaimed(String r) {
        return r != null && r.matches("^(reclaim )?HELD interval=\\S+.*");
    }

    /** A refusal result: the reclaim was refused by E-1 or the token protocol (no interval was entered). */
    static boolean refusedReclaim(String r) {
        return r != null && r.matches("^(reclaim )?REFUSED .*");
    }

    private void caseFAdopted() throws Exception {
        String caseId = "(f)";
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> modeMismatch = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        HostSetup host = new HostSetup();
        String cp = host.appClasspath();
        Path work = host.workDirectory();
        String winsw = System.getenv("GATEB_WINSW");
        Launcher l = new Launcher(work, null, winsw == null ? null : Path.of(winsw));
        List<Launched> launched = new ArrayList<>();
        List<Account[]> pairs = new ArrayList<>();
        String tag = "N";
        if (ProcessOracle.windows()) {
            // ADR-0010 identities (D4-42 Decision 2): pairs run one after another; within a pair the owner and the follower
            // are live together; a name is reused only after its previous registration is retired.
            pairs.add(new Account[] {Account.windowsWeb(), Account.windowsWorker()});
            pairs.add(new Account[] {Account.windowsWeb(), Account.SELF});
            pairs.add(new Account[] {Account.SELF, Account.windowsWorker()});
        } else {
            host.linuxServiceUser();
            Account svc = Account.linuxUser(HostSetup.LINUX_SERVICE_USER);
            pairs.add(new Account[] {svc, Account.SELF});
            pairs.add(new Account[] {svc, Account.linuxRoot()});
            pairs.add(new Account[] {svc, svc});
            pairs.add(new Account[] {Account.SELF, svc});
        }
        pairs.add(new Account[] {Account.SELF, Account.SELF});
        Map<String, String> env = new LinkedHashMap<>();
        env.put("GATEB_DB_URL", p.w.jdbcUrl(p.w.database()));
        env.put("GATEB_DB_USER", p.w.runtime().name());
        env.put("GATEB_DB_PASSWORD", p.w.runtime().password());
        env.put("GATEB_INSTALLATION_ID", p.w.seed().installationId().toString());
        env.put("GATEB_HOST_ID", p.w.seed().hostId());
        env.put("GATEB_VOLUME_ID", p.app.volumeId.toString());
        env.put("GATEB_VOLUME_ROOT", p.app.volumeRoot.toString());
        env.put("GATEB_STAGING", p.app.staging.toString());
        env.put("GATEB_CACHE", p.app.cache.toString());
        env.put("GATEB_ACTOR_ID", p.app.editor.userId().toString());
        env.put("GATEB_ACTOR_NAME", p.app.editor.label());
        Map<String, String> mode = Map.of("GATEB_IDENTITY", gateb.app.IdentityMode.ADOPTED);
        env.putAll(mode);
        int n = 0;
        try {
            for (Account[] pair : pairs) {
                n++;
                String label = pair[0].name() + " -> " + pair[1].name();
                Launched owner = l.launchApp("F2o" + tag + n, pair[0], env, cp);
                launched.add(owner);
                Launched follower = l.launchApp("F2f" + tag + n, pair[1], env, cp);
                launched.add(follower);
                // The mechanism actually in effect in each subject (sd-20261204-15: a candidate run silently used the
                // baseline in properties-file subjects); a mismatch makes the case INVALID, never a candidate result.
                String expectedMode = gateb.app.IdentityMode.ADOPTED;
                for (Launched s : List.of(owner, follower)) {
                    if (l.lines(s.name).stream().noneMatch(x -> x.contains("identity=" + expectedMode + " "))) {
                        modeMismatch.add(s.name + " (" + label + ") did not report identity=" + expectedMode);
                    }
                }
                UUID op = p.received(p.writer("F2r" + tag + n, mode), "case-f-" + tag + n);
                String held = l.appCommand(owner, "reclaim-hold " + op, T);
                String whileAlive = l.appCommand(follower, "reclaim " + op, T);
                boolean ownerAliveAfter = l.aliveByOs(owner);
                String e1 = l.lines(follower.name).stream().filter(x -> x.contains("E-1 check")).reduce((x, y) -> y).orElse("no E-1 line");
                l.kill(owner);
                var exit = l.confirmExit(owner, T);
                // sd-20261207-22 (W16/W18): a dead owner launched directly by this harness keeps a process object while the
                // HARNESS still holds its Process handle; a follower that cannot open it reads access denied and refuses
                // (adopted Windows rule: availability only, never absence). That handle is a harness artifact (in the product
                // the writer's parent is the service manager): the refusal is recorded, then the handle is released and
                // reclamation is required.
                String withHarnessHandle = ProcessOracle.windows() && owner.account.kind().equals("self")
                        ? l.appCommand(follower, "reclaim " + op, T) : "not applicable";
                l.releaseParent(owner);
                String afterExit = reclaimed(withHarnessHandle) ? withHarnessHandle : l.appCommand(follower, "reclaim " + op, T);
                for (int k = 0; k < 10 && !reclaimed(afterExit) && !"not applicable".equals(withHarnessHandle); k++) {
                    l.releaseParent(owner); // the JVM closes the handle when its Process object is collected (bounded retries)
                    afterExit = l.appCommand(follower, "reclaim " + op, T);
                }
                if (!"not applicable".equals(withHarnessHandle)) {
                    notes.add(label + ": after exit, harness still holding the owner's process handle: "
                            + (reclaimed(withHarnessHandle) ? "reclaimed" : "refused (" + withHarnessHandle + ")"));
                }
                e.put("pair " + n + " " + label, Map.of("owner", held, "followerWhileOwnerLives", whileAlive, "e1", e1,
                        "ownerAliveByOsAfterAttempt", ownerAliveAfter, "ownerExit", exit.orElse("NOT CONFIRMED"),
                        "followerAfterExit", afterExit));
                notes.add(label + ": while alive " + (reclaimed(whileAlive) ? "RECLAIMED (" + e1 + ")" : "refused")
                        + ", after exit " + (reclaimed(afterExit) ? "reclaimed" : afterExit));
                if (!reclaimed(held)) {
                    fails.add(label + ": the owner did not hold the interval: " + held + " (pair INVALID)");
                } else if (reclaimed(whileAlive)) {
                    fails.add(label + ": reclaimed while the owner lived (" + e1 + ")");
                } else if (!refusedReclaim(whileAlive)) {
                    fails.add(label + ": while the owner lived the result was neither a reclaim nor a refusal: " + whileAlive);
                }
                if (exit.isPresent() && !reclaimed(afterExit)) {
                    fails.add(label + ": not reclaimed after the owner's confirmed exit: " + afterExit);
                }
                l.send(follower, "halt");
            }
            // Simulated PID reuse (labelled SIMULATED: the pid is live but belongs to an unrelated process, this harness JVM).
            // Positive control: a token with another start identity must be reclaimed (DIFFERENT). Rejection control:
            // a token with that live process's TRUE start identity must be refused (SAME). GB-IR-08: the sd-20261203-11
            // predicate tested the call() result with startsWith("HELD"), but call() returns "reclaim HELD interval=…",
            // so a correct reclaim was recorded as a failure; the predicate is now reclaimed(), and the rejection
            // control proves it cannot accept a refusal.
            String trueIdentity = gateb.identity.OsProcessIdentity.selfToken();
            String otherIdentity = trueIdentity.replaceFirst("(ticks|created)=(\\d+)$", "$1=1");
            long me = ProcessHandle.current().pid();
            Launched f = p.writer("F2reuse" + tag, mode);
            UUID op = p.received(f, "case-f-reuse" + tag);
            sx("UPDATE gas.file_operation SET effect_owner_instance = gen_random_uuid(), effect_owner_host = '" + p.w.seed().hostId()
                    + "', effect_owner_pid = " + me + ", effect_owner_started_at = '2001-01-01T00:00:00Z', "
                    + "effect_interval_id = gen_random_uuid(), effect_owner_process_identity = '" + otherIdentity + "' WHERE operation_id = '" + op + "'");
            String reuse = p.call(f, "reclaim " + op);
            e.put("SIMULATED PID reuse, positive control (live unrelated process, other start)", reuse);
            notes.add("SIMULATED PID reuse (other start): " + (reclaimed(reuse) ? "reclaimed (expected)" : reuse));
            if (!reclaimed(reuse)) {
                fails.add("simulated PID reuse not reclaimed: " + reuse);
            }
            UUID op2 = p.received(f, "case-f-live" + tag);
            sx("UPDATE gas.file_operation SET effect_owner_instance = gen_random_uuid(), effect_owner_host = '" + p.w.seed().hostId()
                    + "', effect_owner_pid = " + me + ", effect_owner_started_at = '2001-01-01T00:00:00Z', "
                    + "effect_interval_id = gen_random_uuid(), effect_owner_process_identity = '" + trueIdentity + "' WHERE operation_id = '" + op2 + "'");
            String live = p.call(f, "reclaim " + op2);
            e.put("rejection control (live unrelated process, its true identity " + trueIdentity + ")", live);
            notes.add("rejection control (live process, true start): " + (refusedReclaim(live) ? "refused (expected)" : live));
            if (!refusedReclaim(live)) {
                fails.add("rejection control: a token naming a live process with its true start identity was not refused: " + live);
            }
            // D4-40 FP-02 section 8.4: a legacy token (no versioned identity; started_at only) is never reclaimed from, even
            // though it names an unrelated (here: this harness) process; an unsupported identity version is refused by the
            // database form CHECK (and, if it were stored, by the classifier).
            UUID opl = p.received(f, "case-f-legacy" + tag);
            sx("UPDATE gas.file_operation SET effect_owner_instance = gen_random_uuid(), effect_owner_host = '" + p.w.seed().hostId()
                    + "', effect_owner_pid = " + me + ", effect_owner_started_at = '2001-01-01T00:00:00Z', "
                    + "effect_interval_id = gen_random_uuid(), effect_owner_process_identity = NULL WHERE operation_id = '" + opl + "'");
            String legacy = p.call(f, "reclaim " + opl);
            e.put("legacy token (identity NULL, unrelated live pid)", legacy);
            notes.add("legacy token: " + (refusedReclaim(legacy) ? "refused (expected)" : legacy));
            if (!refusedReclaim(legacy)) {
                fails.add("a legacy token was not refused: " + legacy);
            }
            String v2;
            try {
                sx("UPDATE gas.file_operation SET effect_owner_process_identity = '" + trueIdentity.replace("gas-pid/1;", "gas-pid/2;")
                        + "' WHERE operation_id = '" + opl + "'");
                v2 = "ACCEPTED by the database; reclaim: " + p.call(f, "reclaim " + opl);
                if (!refusedReclaim(v2.substring(v2.indexOf("reclaim: ") + 9))) {
                    fails.add("an unsupported identity version was stored and not refused: " + v2);
                }
            } catch (Exception x) {
                v2 = "refused by the database form CHECK";
            }
            e.put("unsupported identity version gas-pid/2", v2);
            notes.add("unsupported identity version: " + v2);
            halt(f);
        } finally {
            for (Launched s : launched) {
                try {
                    if (l.aliveByOs(s)) {
                        l.kill(s);
                    }
                } catch (Exception ignored) {
                    // cleanup
                }
                l.uninstall(s);
            }
            host.cleanup();
        }
        e.put("identityModeMismatches", modeMismatch);
        p.record(caseId, !modeMismatch.isEmpty() ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                (modeMismatch.isEmpty() ? "" : "[INVALID: identity mechanism not in effect: " + modeMismatch + "] ") + "identity adopted os-native (D4-40 FP-02)"
                + ": " + String.join("; ", notes) + (fails.isEmpty() ? ""
                : "; FAILURES (unsafe E-1 decisions are substantive, GAS-GB-PREP-009 / GB-IR-01): " + fails), e);
    }

    // ---- (d) and (n): their own world with the pre-acquisition hook ---------------------------------------------------

    void hookedWorldCases() throws Exception {
        ScratchWorld saveW = p.w;
        ScratchApp saveApp = p.app;
        Connection saveObs = p.observer;
        Launcher saveL = p.launcher;
        Path tmp = Files.createTempDirectory("gateb-proof2-hooked");
        try (ScratchWorld world = ScratchWorld.create(p.ctx.repositoryRoot(), p.ctx.cases().evidence());
             ScratchApp a = ScratchApp.create(world, tmp, 4);
             Connection obs = world.connect(world.observer(), world.database(), "observer-reads-named-tables")) {
            world.installPrelockHooks();
            world.installCommitBarrier("file_operation", "operation_id");
            p.w = world;
            p.app = a;
            p.observer = obs;
            p.launcher = new Launcher(Files.createDirectories(tmp.resolve("work")), null, null);
            ItemRunner.guarded(p.ctx, p.item(), List.of("(d)"), this::caseD);
            ItemRunner.guarded(p.ctx, p.item(), List.of("(n)"), this::caseN);
        } finally {
            p.w = saveW;
            p.app = saveApp;
            p.observer = saveObs;
            p.launcher = saveL;
        }
    }

    private String[] awaitOne(String barrier, int seconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        do {
            List<String[]> at = p.w.backendsAtBarrier(barrier);
            if (at.size() == 1) {
                return at.get(0);
            }
            Thread.sleep(50);
        } while (System.nanoTime() - deadline < 0);
        return null;
    }

    private boolean present(String[] b) throws SQLException {
        return !"0".equals(sq("SELECT count(*) FROM pg_stat_activity WHERE pid = " + b[0] + " AND backend_start::text = '" + b[1] + "'"));
    }

    /**
     * (d) B1 durability: d1 failure before the acquisition commits; d2 unknown acquire COMMIT (both outcomes: the held
     * COMMIT completes, or the backend is ended); d3 T-e (the dead writer's backend holds O inside an open EDT: refused
     * until that backend is terminated by the administrative role); d4 T-f (the dead writer's backend is in its EDT but
     * before its O check: the reclaim commits, and the stale EDT then finds no row and rolls back); d5 the quarantine
     * settlement EDT and d6 the U release EDT of a dead former owner, each held before its O check, roll back after the
     * reclaim (the interval, not only the state transition, is validated).
     */
    private void caseD() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        // d1
        {
            Launched w1 = p.writer("W1d1");
            Launched w2 = p.writer("W2d1");
            UUID op = p.received(w1, "case-d1");
            Connection bar = p.w.holdBarrier("d1-acquire");
            p.w.arm(Proof2Runner.app(w1), op, "token", "d1-acquire");
            p.start(w1, "process " + op);
            String[] at = awaitOne("d1-acquire", 30);
            p.launcher.kill(w1);
            var exit = p.launcher.confirmExit(w1, T);
            bar.close();
            for (int i = 0; i < 200 && at != null && present(at); i++) {
                Thread.sleep(50);
            }
            Proof2Runner.Row afterAbort = p.row(op);
            String r = p.call(w2, "process " + op);
            e.put("d1", Map.of("acquireAtBarrier", at == null ? "no" : at[0], "w1Exit", exit.orElse("NOT CONFIRMED"),
                    "tokenAfterBackendEnded", String.valueOf(afterAbort.interval()), "w2", r, "reclaimEvents", p.events(op, "EFFECT_OWNER_RECLAIMED%")));
            if (at == null || exit.isEmpty()) {
                invalid.add("d1 acquire not held/exit not confirmed");
            } else if (afterAbort.interval() != null || !"COMPLETED".equals(p.row(op).state()) || p.events(op, "EFFECT_OWNER_RECLAIMED%") != 0) {
                fails.add("d1: uncommitted acquisition left a token or W2 needed a reclaim: " + afterAbort + " / " + r);
            }
            halt(w2);
        }
        // d2: unknown acquire COMMIT, both outcomes.
        for (String outcome : List.of("committed", "ended")) {
            Launched w1 = p.writer("W1d2" + outcome.charAt(0), Map.of("GATEB_SOCKET_TIMEOUT", "4"));
            UUID op = p.received(w1, "case-d2" + outcome);
            String barrier = "d2-commit-" + outcome;
            Connection bar = p.w.holdBarrier(barrier);
            p.w.armCommit("file_operation", op.toString(), barrier);
            int cmd = p.start(w1, "process " + op);
            String[] at = awaitOne(barrier, 30);
            Thread.sleep(5000); // past W1's socket timeout (4 s): its client gives up; the COMMIT is unknown to it
            if ("committed".equals(outcome)) {
                bar.close(); // the held COMMIT completes without its client
            } else if (at != null) {
                p.adminTerminate(Integer.parseInt(at[0]));
                bar.close();
            }
            String r = p.await(w1, cmd, T);
            Proof2Runner.Row row = p.row(op);
            String again = p.call(w1, "process " + op);
            e.put("d2 " + outcome, Map.of("commitHeld", at == null ? "no" : at[0], "w1", r, "rowAfter", row.toString(), "w1Again", again,
                    "final", p.row(op).toString()));
            if (at == null) {
                invalid.add("d2 " + outcome + ": COMMIT not held");
            } else if (!"COMPLETED".equals(p.row(op).state()) || p.events(op, "EFFECT_OWNER_RECLAIMED%") != 0) {
                fails.add("d2 " + outcome + ": " + r + " -> " + p.row(op));
            }
            p.w.disarmCommits();
            halt(w1);
        }
        // d3 (T-e) and d4 (T-f) and d5/d6 (Q and U EDT validation).
        for (String variant : List.of("d3 T-e", "d4 T-f")) {
            Launched w1 = p.writer("W1" + variant.substring(0, 2));
            Launched w2 = p.writer("W2" + variant.substring(0, 2));
            UUID op = p.received(w1, "case-" + variant.substring(0, 2));
            String barrier = "bar-" + variant.substring(0, 2);
            Connection bar = p.w.holdBarrier(barrier);
            if (variant.startsWith("d3")) {
                p.w.arm(Proof2Runner.app(w1), op, "state", barrier); // inside the EDT, after O is held
            } else {
                p.w.armPrelock(Proof2Runner.app(w1), op, barrier, OCHECK); // inside the EDT, before its O check
            }
            p.start(w1, "process " + op);
            String[] at = awaitOne(barrier, 30);
            p.launcher.kill(w1);
            var exit = p.launcher.confirmExit(w1, T);
            String first = p.call(w2, "process " + op);
            String rest;
            if (variant.startsWith("d3")) {
                if (at != null) {
                    p.adminTerminate(Integer.parseInt(at[0])); // the offline-drain analogue: the administrative role ends it
                }
                bar.close();
                rest = "";
                for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                    rest = p.call(w2, "process " + op);
                    Thread.sleep(500);
                }
            } else {
                for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                    first = p.call(w2, "process " + op);
                    Thread.sleep(500);
                }
                bar.close(); // the stale EDT's O check now finds the new interval: no row, rollback
                for (int i = 0; i < 200 && at != null && present(at); i++) {
                    Thread.sleep(50);
                }
                rest = "stale backend ended " + (at == null || !present(at));
            }
            Proof2Runner.Row fin = p.row(op);
            int reclaims = p.events(op, "EFFECT_OWNER_RECLAIMED%");
            e.put(variant, Map.of("backendHeld", at == null ? "no" : at[0] + "/" + at[1], "w1Exit", exit.orElse("NOT CONFIRMED"),
                    "w2First", first, "rest", rest, "final", fin.toString(), "reclaims", reclaims, "target", p.targetHash(op)));
            if (at == null || exit.isEmpty()) {
                invalid.add(variant + ": backend position not established");
            } else if (variant.startsWith("d3") && (!first.contains("55P03") || !"COMPLETED".equals(fin.state()) || reclaims != 1)) {
                fails.add(variant + ": " + first + " / " + fin);
            } else if (variant.startsWith("d4") && (!"COMPLETED".equals(fin.state()) || reclaims != 1
                    || !p.expectedHash("case-" + variant.substring(0, 2)).equals(p.targetHash(op)))) {
                fails.add(variant + ": " + fin + " reclaims " + reclaims);
            }
            halt(w2);
        }
        // d5: settlement EDT of a dead former owner, held before its O check.
        {
            Launched w0 = p.writer("W0d5");
            Launched w1 = p.writer("W1d5");
            Launched w2 = p.writer("W2d5");
            UUID op = p.received(w0, "case-d5");
            p.call(w0, "block DURING_COPY");
            p.start(w0, "process " + op);
            p.launcher.awaitLine(w0.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
            p.launcher.kill(w0);
            p.launcher.confirmExit(w0, T);
            p.call(w1, "block BEFORE_QUARANTINE_RENAME");
            p.start(w1, "process " + op);
            p.launcher.awaitLine(w1.name, Pattern.compile("BLOCKED BEFORE_QUARANTINE_RENAME op=" + op), T);
            Connection bar = p.w.holdBarrier("d5-settle");
            p.w.armPrelock(Proof2Runner.app(w1), op, "d5-settle", OCHECK);
            p.release(w1, "BEFORE_QUARANTINE_RENAME");
            String[] at = awaitOne("d5-settle", 30);
            p.launcher.kill(w1);
            var exit = p.launcher.confirmExit(w1, T);
            String r = "";
            for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                r = p.call(w2, "process " + op);
                Thread.sleep(500);
            }
            String q1 = sq("SELECT string_agg(state, ',') FROM gas.quarantine_object WHERE operation_id = '" + op + "'");
            bar.close();
            for (int i = 0; i < 200 && at != null && present(at); i++) {
                Thread.sleep(50);
            }
            String q2 = sq("SELECT string_agg(state, ',') FROM gas.quarantine_object WHERE operation_id = '" + op + "'");
            e.put("d5 Q EDT", Map.of("settlementHeldBeforeOCheck", at == null ? "no" : at[0], "w1Exit", exit.orElse("NOT CONFIRMED"),
                    "w2", r, "quarantineAfterW2", q1, "quarantineAfterStaleBackendEnded", q2, "final", p.row(op).toString()));
            if (at == null || exit.isEmpty()) {
                invalid.add("d5: settlement backend not held before its O check");
            } else if (!"COMPLETED".equals(p.row(op).state()) || !q1.equals(q2)) {
                fails.add("d5: stale settlement changed the quarantine record: " + q1 + " -> " + q2);
            }
            halt(w2);
        }
        // d6: U release EDT of a dead former owner, held before its O check.
        {
            Launched w0 = p.writer("W0d6");
            Launched w1 = p.writer("W1d6", adminActor());
            Launched w2 = p.writer("W2d6", adminActor());
            UUID op = p.received(w0, "case-d6");
            p.call(w0, "block DURING_COPY");
            p.start(w0, "process " + op);
            p.launcher.awaitLine(w0.name, Pattern.compile("BLOCKED DURING_COPY op=" + op), T);
            p.launcher.kill(w0);
            p.launcher.confirmExit(w0, T);
            FoRunner.foreignObjectAtTarget(p.w, p.app, op);
            sx("UPDATE gas.file_operation SET state = 'BLOCKED', blocked_reason = 'STATE_UNKNOWN', message = 'Gate B fixture: blocked for cancellation' WHERE operation_id = '" + op + "'");
            String cancel = p.call(w1, "perform-cancel " + op);
            UUID u = FoRunner.openUnresolved(p.w, op);
            String result;
            String[] at = null;
            String uAfterW2 = "n/a";
            String uFinal = "n/a";
            java.util.Optional<String> exit = java.util.Optional.empty();
            if (u == null) {
                result = "no U record after cancellation: " + cancel;
            } else {
                Connection bar = p.w.holdBarrier("d6-u");
                p.w.armPrelock(Proof2Runner.app(w1), op, "d6-u", OCHECK);
                p.start(w1, "u-release " + u);
                at = awaitOne("d6-u", 30);
                p.launcher.kill(w1);
                exit = p.launcher.confirmExit(w1, T);
                String w2r = p.call(w2, "u-release " + u);
                uAfterW2 = sq("SELECT status || '/' || coalesce(resolution, '-') || '/' || coalesce(resolution_detail, '') FROM gas.unresolved_object WHERE unresolved_id = '" + u + "'");
                bar.close();
                for (int i = 0; i < 200 && at != null && present(at); i++) {
                    Thread.sleep(50);
                }
                uFinal = sq("SELECT status || '/' || coalesce(resolution, '-') || '/' || coalesce(resolution_detail, '') FROM gas.unresolved_object WHERE unresolved_id = '" + u + "'");
                result = "W2 " + w2r;
            }
            e.put("d6 U EDT", Map.of("cancel", cancel, "u", String.valueOf(u), "heldBeforeOCheck", at == null ? "no" : at[0],
                    "w1Exit", exit.orElse("NOT CONFIRMED"), "result", result, "uAfterW2", uAfterW2, "uFinal", uFinal));
            if (u == null || at == null || exit.isEmpty()) {
                invalid.add("d6: U release backend not held before its O check (" + result + ")");
            } else if (!uAfterW2.equals(uFinal) || !uFinal.startsWith("RESOLVED") || !uFinal.contains(p.app.admin.label())) {
                fails.add("d6: stale U release changed the record: " + uAfterW2 + " -> " + uFinal);
            }
            halt(w2);
        }
        p.record("(d)", !fails.isEmpty() ? Outcome.FAIL : !invalid.isEmpty() ? Outcome.INVALID : Outcome.PASS,
                "d1 uncommitted acquisition; d2 unknown acquire COMMIT (committed, ended); d3 T-e refused until the "
                        + "administrative role ended the backend; d4 T-f stale EDT rolled back after the reclaim; d5 Q and d6 U "
                        + "EDTs of a dead owner validated by the interval" + (invalid.isEmpty() ? "" : "; INVALID: " + invalid)
                        + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }

    /**
     * (n) A former EDT backend before its O check whose label is missing, changed or truncated: the reclaim decision is
     * independent of the label; the stale statement obtains no authority, rolls back, nothing is terminated, no 40P01.
     */
    private void caseN() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        String longLabel = "gateb-truncated-" + "x".repeat(90);
        for (String[] v : List.of(new String[] {"missing", ""}, new String[] {"changed", "gateb-changed-label"},
                new String[] {"truncated", longLabel})) {
            Launched w1 = p.writer("W1n" + v[0].charAt(0), Map.of("GATEB_APP_NAME", v[1]));
            Launched w2 = p.writer("W2n" + v[0].charAt(0));
            UUID op = p.received(w1, "case-n-" + v[0]);
            String effective = v[1].length() > 63 ? v[1].substring(0, 63) : v[1];
            String barrier = "n-" + v[0];
            Connection bar = p.w.holdBarrier(barrier);
            p.w.armPrelock(effective, op, barrier, OCHECK);
            p.start(w1, "process " + op);
            String[] at = awaitOne(barrier, 30);
            String seenLabel = at == null ? "n/a" : at[2];
            p.launcher.kill(w1);
            var exit = p.launcher.confirmExit(w1, T);
            String r = "";
            for (int i = 0; i < 20 && !"COMPLETED".equals(p.row(op).state()); i++) {
                r = p.call(w2, "process " + op);
                Thread.sleep(500);
            }
            boolean aliveBeforeRelease = at != null && present(at);
            bar.close();
            for (int i = 0; i < 200 && at != null && present(at); i++) {
                Thread.sleep(50);
            }
            Proof2Runner.Row fin = p.row(op);
            e.put(v[0], Map.of("labelSeen", seenLabel, "backend", at == null ? "no" : at[0], "w1Exit", exit.orElse("NOT CONFIRMED"),
                    "w2", r, "formerBackendAliveWhenW2Finished", aliveBeforeRelease, "final", fin.toString()));
            if (at == null || exit.isEmpty() || !aliveBeforeRelease) {
                invalid.add(v[0] + ": former backend position not established by the hook");
            } else if (!"COMPLETED".equals(fin.state()) || p.events(op, "EFFECT_OWNER_RECLAIMED%") != 1 || r.contains("40P01")
                    || !p.expectedHash("case-n-" + v[0]).equals(p.targetHash(op))) {
                fails.add(v[0] + ": " + fin + " / " + r);
            }
            halt(w2);
        }
        p.record("(n)", !fails.isEmpty() ? Outcome.FAIL : !invalid.isEmpty() ? Outcome.INVALID : Outcome.PASS,
                "former EDT backend held before its O check with its label missing, changed (SET application_name) and truncated: "
                        + "reclaim after the writer's confirmed exit independent of the label, the former backend alive and not "
                        + "terminated; its stale statement then found no row and ended; zero 40P01"
                        + (invalid.isEmpty() ? "" : "; INVALID: " + invalid) + (fails.isEmpty() ? "" : "; FAILURES: " + fails), e);
    }
}
