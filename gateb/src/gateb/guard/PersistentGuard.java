package gateb.guard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-41 CP-06 (FP-IR-01, GAS-P4-012; D4-41H): the dedicated, fail-closed authority for Gate B PERSISTENT
 * PREPARATION observations on owner-hosted VMs. Separate from {@link Au9Guard} (formal proofs) and
 * {@link ShakedownGuard} (hosted shakedowns); neither can satisfy it and it can satisfy neither.
 * <p>
 * Governing direction (independent review FP-12): the owner may separately authorise Gate B persistent preparation
 * observations through a dedicated owner-approved record naming the exact immutable implementation and procedure
 * baseline, allowed guest identifiers and configurations, host and approved paths, validated media, named schedules and
 * operations, time window, resources, evidence destinations and evidence classification. Results are labelled
 * {@value #CLASSIFICATION}. The record grants no AU-9, network-filesystem, Gate C or WP2 authority.
 * <p>
 * <b>Record</b> {@value #RECORD} (absent: NOT AUTHORIZED). Exactly the keys of {@link #KEYS}, each once, no other key,
 * no {@code decision=} line (the only form {@link Au9Guard} accepts) and no {@code authorization=} line (the
 * shakedown form). <b>Owner-approved digest</b>: the variable {@value #ENV} must equal the SHA-256 of the record bytes.
 * The guard then requires: the requested schedule and operation listed; the requested guest listed with its
 * configuration; the current machine digest equal to the record's host (host-side operations) or to the requested
 * guest's digest (guest-side recorders); the clean implementation commit and the procedure digest equal to the
 * record's; now within the validity window; and no AU-9 or shakedown context present.
 */
public final class PersistentGuard {

    public static final String RECORD = "gateb/PERSISTENT-PREPARATION.authorization";
    public static final String ENV = "GAS_GATEB_PV";
    public static final String CLASSIFICATION = "PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE";
    public static final String GRANTS = "none beyond the named schedules and operations; no AU-9, no network-filesystem, no Gate C, no WP2";

    public static final Set<String> SCHEDULES = Set.of("V-H-5", "V-H-6", "D-8-identity", "D-8-linux-exclusion");
    public static final Set<String> OPERATIONS = Set.of("media", "provision", "setup", "record", "resume", "checkpoint", "export", "cleanup");

    static final List<String> KEYS = List.of("record", "owner_decision", "classification", "grants", "implementation_commit",
            "procedure_sha256", "host_machine_sha256", "guests", "media", "schedules", "operations", "workspace", "evidence",
            "resources", "valid_from", "valid_until");

    private static final Pattern RECORD_ID = Pattern.compile("PV-[0-9]{2,3}");
    private static final Pattern DECISION_ID = Pattern.compile("D4-[0-9]{2,3}");
    private static final Pattern COMMIT = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");
    /** name:os:vcpu:memoryMB:diskGB:machineSha256 */
    private static final Pattern GUEST = Pattern.compile("(GAS-GateB-[A-Za-z0-9-]+):(ubuntu-24\\.04|windows-server-2025):([1-9]):([0-9]{3,5}):([0-9]{2,3}):([0-9a-f]{64}|unprovisioned)");
    private static final Pattern MEDIA = Pattern.compile("[A-Za-z0-9._-]+:[0-9a-f]{64}");
    private static final Pattern RESOURCES = Pattern.compile("workspace_gb=([0-9]{1,3}),free_floor_gb=([0-9]{1,3}),active_guests=1");

    /** A requested use of the authority. {@code machineSha256}: the current machine's identifier digest. */
    public record Request(String schedule, String operation, String guest, boolean hostSide, String machineSha256,
                          String headCommit, boolean cleanTree, String procedureSha256, Instant now) {
    }

    public record Verdict(boolean authorized, String detail, Map<String, String> record) {
        static Verdict refuse(String why) {
            return new Verdict(false, "PERSISTENT PREPARATION GUARD: REFUSED. " + why, Map.of());
        }
    }

    private PersistentGuard() {
    }

    public static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Strict key=value parsing: every key of {@link #KEYS} exactly once; anything else is a refusal reason. */
    static Object parse(String text) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : text.split("\n", -1)) {
            String l = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
            if (l.isEmpty() || l.startsWith("#")) {
                continue;
            }
            int eq = l.indexOf('=');
            if (eq <= 0) {
                return "malformed line: " + l;
            }
            String k = l.substring(0, eq);
            if (k.equals("decision") || k.equals("authorization")) {
                return "the record carries a " + k + "= line (AU-9 or shakedown form); a persistent record never does";
            }
            if (!KEYS.contains(k)) {
                return "unknown key " + k;
            }
            if (m.put(k, l.substring(eq + 1)) != null) {
                return "duplicate key " + k;
            }
        }
        for (String k : KEYS) {
            if (!m.containsKey(k)) {
                return "missing key " + k;
            }
        }
        return m;
    }

    /** Pure evaluation (the self-check drives it with synthetic records only). */
    public static Verdict evaluate(String recordText, String envDigest, boolean au9Context, boolean shakedownContext, Request rq) {
        if (recordText == null) {
            return Verdict.refuse("record " + RECORD + " is absent: persistent preparation NOT AUTHORIZED");
        }
        if (au9Context || shakedownContext) {
            return Verdict.refuse("an AU-9 or shakedown authority context is present; persistent preparation never shares it");
        }
        String digest = sha256(recordText.getBytes(StandardCharsets.UTF_8));
        if (envDigest == null || !envDigest.strip().equals(digest)) {
            return Verdict.refuse(ENV + " does not equal the SHA-256 of the record (owner-approved digest " + digest + ")");
        }
        Object p = parse(recordText);
        if (p instanceof String why) {
            return Verdict.refuse(why);
        }
        @SuppressWarnings("unchecked") Map<String, String> r = (Map<String, String>) p;
        if (!RECORD_ID.matcher(r.get("record")).matches() || !DECISION_ID.matcher(r.get("owner_decision")).matches()) {
            return Verdict.refuse("record or owner_decision identifier malformed");
        }
        if (!r.get("classification").equals(CLASSIFICATION) || !r.get("grants").equals(GRANTS)) {
            return Verdict.refuse("classification or grants differ from the required text");
        }
        if (!COMMIT.matcher(r.get("implementation_commit")).matches() || !SHA.matcher(r.get("procedure_sha256")).matches()
                || !SHA.matcher(r.get("host_machine_sha256")).matches()) {
            return Verdict.refuse("implementation commit, procedure digest or host digest malformed");
        }
        Map<String, String[]> guests = new LinkedHashMap<>();
        for (String g : r.get("guests").split(",")) {
            var gm = GUEST.matcher(g);
            if (!gm.matches() || guests.put(gm.group(1), new String[] {gm.group(2), gm.group(3), gm.group(4), gm.group(5), gm.group(6)}) != null) {
                return Verdict.refuse("guest entry malformed or duplicated: " + g);
            }
            // D4-41 CP-06: only the approved guest configurations (vCPU:memory MB:dynamic disk GB).
            String config = gm.group(3) + ":" + gm.group(4) + ":" + gm.group(5);
            if (!config.equals(gm.group(2).startsWith("ubuntu") ? "2:4096:40" : "2:6144:80")) {
                return Verdict.refuse("guest " + gm.group(1) + " configuration " + config + " is not the approved one");
            }
        }
        for (String md : r.get("media").split(",")) {
            if (!MEDIA.matcher(md).matches()) {
                return Verdict.refuse("media entry malformed: " + md);
            }
        }
        List<String> schedules = List.of(r.get("schedules").split(","));
        List<String> operations = List.of(r.get("operations").split(","));
        if (!SCHEDULES.containsAll(schedules) || !OPERATIONS.containsAll(operations)
                || schedules.size() != Set.copyOf(schedules).size() || operations.size() != Set.copyOf(operations).size()) {
            return Verdict.refuse("unknown or duplicated schedule or operation");
        }
        var res = RESOURCES.matcher(r.get("resources"));
        if (!res.matches() || Integer.parseInt(res.group(1)) > 140 || Integer.parseInt(res.group(2)) < 30) {
            return Verdict.refuse("resources must be workspace_gb<=140,free_floor_gb>=30,active_guests=1");
        }
        String ev = r.get("evidence").toLowerCase(java.util.Locale.ROOT);
        if (!r.get("workspace").equalsIgnoreCase("F:\\GAS-GateB")
                || !(ev.equals("f:\\gas-gateb\\evidence") || ev.startsWith("f:\\gas-gateb\\evidence\\"))
                || ev.contains("..") || ev.contains("/")) {
            return Verdict.refuse("workspace or evidence destination outside the approved F:\\GAS-GateB tree");
        }
        Instant from;
        Instant until;
        try {
            from = Instant.parse(r.get("valid_from"));
            until = Instant.parse(r.get("valid_until"));
        } catch (DateTimeParseException e) {
            return Verdict.refuse("validity window malformed");
        }
        if (!until.isAfter(from) || rq.now().isBefore(from) || !rq.now().isBefore(until)) {
            return Verdict.refuse("outside the validity window " + from + " .. " + until);
        }
        // Host-side preparation operations (media, provision, setup, checkpoint, export, cleanup) may be requested without
        // a schedule; recording and resuming always name one.
        boolean scheduleFree = rq.schedule() == null && rq.hostSide()
                && Set.of("media", "provision", "setup", "checkpoint", "export", "cleanup").contains(rq.operation());
        if ((!scheduleFree && !schedules.contains(rq.schedule())) || !operations.contains(rq.operation())) {
            return Verdict.refuse("schedule " + rq.schedule() + " / operation " + rq.operation() + " not in the record's scope");
        }
        if (!rq.cleanTree() || !r.get("implementation_commit").equals(rq.headCommit())) {
            return Verdict.refuse("the executing code is not the record's clean implementation commit (" + rq.headCommit()
                    + (rq.cleanTree() ? "" : ", tree not clean") + ")");
        }
        if (!r.get("procedure_sha256").equals(rq.procedureSha256())) {
            return Verdict.refuse("the procedure (gateb/vm/README.md) differs from the approved baseline");
        }
        if (rq.hostSide()) {
            if (!r.get("host_machine_sha256").equals(rq.machineSha256())) {
                return Verdict.refuse("this host is not the record's host");
            }
            if (rq.guest() != null && !guests.containsKey(rq.guest())) {
                return Verdict.refuse("guest " + rq.guest() + " not named by the record");
            }
        } else {
            String[] g = guests.get(rq.guest());
            if (g == null) {
                return Verdict.refuse("guest " + rq.guest() + " not named by the record");
            }
            if (!g[4].equals(rq.machineSha256())) {
                return Verdict.refuse("this machine is not the record's guest " + rq.guest());
            }
        }
        return new Verdict(true, "PERSISTENT PREPARATION AUTHORIZED by " + r.get("record") + " (" + r.get("owner_decision")
                + ") for " + rq.schedule() + "/" + rq.operation() + "; results labelled " + CLASSIFICATION, Map.copyOf(r));
    }

    /** Reads the real record, variable and context; {@code rq} carries the requested scope and observed identities. */
    public static Verdict evaluate(Path repositoryRoot, Request rq) {
        Path record = repositoryRoot.resolve(RECORD);
        String text;
        try {
            text = Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS) ? Files.readString(record, StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return Verdict.refuse("record unreadable: " + e.getClass().getSimpleName());
        }
        boolean au9 = System.getenv(Au9Guard.ENV) != null || Files.exists(repositoryRoot.resolve(Au9Guard.RECORD));
        boolean shakedown = System.getenv(ShakedownGuard.ENV) != null;
        return evaluate(text, System.getenv(ENV), au9, shakedown, rq);
    }

    /**
     * The request for this process: the clean HEAD commit of {@code repositoryRoot} (git), the SHA-256 of
     * {@code gateb/vm/README.md}, the SHA-256 of this machine's identifier and the current time.
     */
    public static Request requestFor(Path repositoryRoot, String schedule, String operation, String guest, boolean hostSide) {
        String head;
        boolean clean = false;
        try {
            head = run(repositoryRoot, "git", "-C", repositoryRoot.toString(), "rev-parse", "HEAD").strip();
            clean = run(repositoryRoot, "git", "-C", repositoryRoot.toString(), "status", "--porcelain").isBlank();
        } catch (IOException e) {
            head = "unreadable";
        }
        String procedure;
        try {
            procedure = sha256(Files.readAllBytes(repositoryRoot.resolve("gateb/vm/README.md")));
        } catch (IOException e) {
            procedure = "unreadable";
        }
        String machine;
        try {
            var m = gateb.identity.MachineIdentifier.read();
            machine = m instanceof gateb.identity.MachineIdentifier.Valid v ? sha256(v.value().getBytes(StandardCharsets.UTF_8)) : "refused";
        } catch (RuntimeException e) {
            machine = "unreadable";
        }
        return new Request(schedule, operation, guest, hostSide, machine, head, clean, procedure, Instant.now());
    }

    private static String run(Path dir, String... cmd) throws IOException {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        try {
            if (!p.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("timed out: " + String.join(" ", cmd));
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.exitValue() != 0) {
                throw new IOException(String.join(" ", cmd) + " exited " + p.exitValue());
            }
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
    }

    /** Exits the JVM with status 3 unless the persistent-preparation authority covers {@code rq}. */
    public static Verdict require(Path repositoryRoot, Request rq) {
        Verdict v = evaluate(repositoryRoot, rq);
        if (!v.authorized()) {
            System.err.println(v.detail());
            System.exit(3);
        }
        System.err.println(v.detail());
        return v;
    }

    /** True when any persistent-preparation context is present (formal execution must then refuse). */
    public static boolean contextPresent(Path repositoryRoot) {
        return System.getenv(ENV) != null || Files.exists(repositoryRoot.resolve(RECORD), LinkOption.NOFOLLOW_LINKS);
    }
}
