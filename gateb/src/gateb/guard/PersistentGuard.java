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
 * shakedown form). <b>Owner-approved digest</b>: must equal the SHA-256 of the record bytes. Under D4-41 it was read
 * from the variable {@value #ENV}; D4-42 FC-05 replaces that with the independent channel below.
 * The guard then requires: the requested schedule and operation listed; the requested guest listed with its
 * configuration; the current machine digest equal to the record's host (host-side operations) or to the requested
 * guest's digest (guest-side recorders); the clean implementation commit and the procedure digest equal to the
 * record's; now within the validity window; and no AU-9 or shakedown context present.
 * <p>
 * <b>D4-42 FC-05.</b>
 * <ul>
 *   <li><b>Independent owner digest channel.</b> The approved digest is never taken from the caller: a set
 *       {@value #ENV} is itself a refusal. Host-side operations read it from the owner-set GitHub repository variable
 *       {@value #HOST_VARIABLE} (through the owner's authenticated GitHub CLI at its installed path; the builder never
 *       sets it). Guest-side recorders read it from the read-only authority medium (an optical image the host builds
 *       and attaches only after verifying the host channel; {@link OwnerDigestChannel}). A caller that writes both a
 *       record and a digest into its own environment or files therefore gains nothing.</li>
 *   <li><b>Executable binding.</b> The record names {@code build_sha256} (the class tree this guard was loaded from),
 *       {@code scripts_sha256} (the whole {@code gateb/vm} tree of the clean checkout) and {@code jdk}. A host operation
 *       must be invoked by a script inside that tree.</li>
 *   <li><b>Two stages.</b> {@code stage=provision} admits only host operations media, provision, setup, authority,
 *       export (enrolment statements) and cleanup, for guests that are all {@code unprovisioned}, with
 *       {@code schedules=none}; no guest-side recorder runs. {@code stage=record} admits a guest-side recorder only
 *       for a guest enrolled by its own machine digest (a clone or rebuild is a different guest entry, enrolled
 *       separately). It admits no media or provisioning operation.</li>
 * </ul>
 * <p>
 * <b>D4-43 CP-04.</b>
 * <ul>
 *   <li><b>Exact bytes.</b> The digest is computed over the record's raw bytes (strict UTF-8 decoding; malformed text is
 *       refused), and an authorizing verdict carries exactly those bytes, so a consumer (the authority-medium builder)
 *       transfers the validated bytes and never re-reads the record.</li>
 *   <li><b>Generation.</b> The record names {@code generation=N}. A machine never admits a lower generation than one it
 *       already admitted (its high-water mark: {@code .git/gateb-authority-generation} in a guest checkout,
 *       {@code F:\GAS-GateB\admitted-generations.txt} on the host).</li>
 *   <li><b>Stale compiled artifact.</b> The executing class tree must carry the stamp {@value #SOURCES_STAMP} written by
 *       {@code gateb/build.sh|ps1} and equal to the digest of the checkout's {@code gateb/src} tree now.</li>
 *   <li><b>Guest medium.</b> A guest-side recorder is admitted only with exactly one admitted authority medium whose
 *       record copy is byte-identical to the checkout's record and whose descriptor names this record, generation,
 *       stage, guest, enrolled machine, record digest and expiry ({@link #mediumProblem}).</li>
 * </ul>
 * <p>
 * <b>D4-44 CP-02 (D4-43-IR-02).</b> The record names {@code schedule_sha256}: the digest of the owner-approved
 * expected-evidence schedule and retention contract {@link EvidenceSchedule#FILE} (an independently digest-bound
 * companion; a record without the key, which is every record before D4-44, is refused). The real-path evaluation reads
 * the checkout's schedule once, requires {@link EvidenceSchedule#bindingProblem} to hold (digest, record, generation,
 * baseline, enrolled guests, schedules and operations, and any supersession) and carries the admitted schedule bytes in
 * the verdict, so recorders, export and cleanup all consume the same approved schedule.
 * <p>
 * <b>D4-45 CP-04 (D4-44-IR-01) — compatible stage representations.</b>
 * <ul>
 *   <li><b>stage=provision</b> carries the explicit EMPTY evidence contract {@code schedule_sha256=none}, with
 *       {@code schedules=none}, every guest {@code unprovisioned} and operations within {@link #PROVISION_OPERATIONS}
 *       (media, provision, setup). The verdict carries no schedule; no schedule file may be present (an inserted
 *       evidence contract is refused); no guest-side recorder, authority medium, export, retention or cleanup exists in
 *       this stage. No dummy machine digest or case is ever needed.</li>
 *   <li><b>stage=record</b> is unchanged: an enrolled, digest-bound, non-empty schedule.</li>
 *   <li><b>One host-operation rule.</b> A host step never records, so every host operation may be requested without a
 *       schedule (a named schedule must still be the record's); a guest-side recorder always names its schedule. This
 *       removes the separate schedule-free list under which starting a guest for record/resume was never admissible
 *       (GAS-P4-034).</li>
 * </ul>
 * The real-path evaluation reads the owner channel once ({@link #evaluate(Path, Request)}) and passes the reading to
 * {@link #evaluate(Path, Request, OwnerDigestChannel.Reading)}, the single composition every control exercises.
 */
public final class PersistentGuard {

    public static final String RECORD = "gateb/PERSISTENT-PREPARATION.authorization";
    public static final String ENV = "GAS_GATEB_PV";
    /** D4-42 FC-05: the owner-set repository variable holding the approved record digest (host channel). */
    public static final String HOST_VARIABLE = "GAS_GATEB_PV_APPROVED";
    public static final String CLASSIFICATION = "PERSISTENT PREPARATION OBSERVATION — NOT GATE B EVIDENCE";
    /** D4-43 CP-04: stamp file in the class tree: the digest of the gateb/src tree it was compiled from. */
    public static final String SOURCES_STAMP = "gateb-build.sources.sha256";
    public static final String GRANTS = "none beyond the named schedules and operations; no AU-9, no network-filesystem, no Gate C, no WP2";

    public static final Set<String> SCHEDULES = Set.of("V-H-5", "V-H-6", "D-8-identity", "D-8-linux-exclusion");
    public static final Set<String> OPERATIONS = Set.of("media", "provision", "setup", "authority", "record", "resume", "checkpoint",
            "export", "cleanup");
    /** D4-45 CP-04: stage 1 (provisioning; enrolment is a separately witnessed read-only capture): host operations only. */
    public static final Set<String> PROVISION_OPERATIONS = Set.of("media", "provision", "setup");
    /** D4-45 CP-04: the explicit empty evidence contract of a provision-stage record. */
    public static final String EMPTY_EVIDENCE_CONTRACT = "none";
    /** D4-42 FC-05 stage 2 (recording on enrolled guests). */
    public static final Set<String> RECORD_OPERATIONS = Set.of("setup", "authority", "record", "resume", "checkpoint", "export", "cleanup");

    static final List<String> KEYS = List.of("record", "owner_decision", "classification", "grants", "stage", "generation", "implementation_commit",
            "procedure_sha256", "build_sha256", "scripts_sha256", "jdk", "host_machine_sha256", "guests", "media", "schedules",
            "operations", "workspace", "evidence", "resources", "valid_from", "valid_until", "schedule_sha256");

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
                          String headCommit, boolean cleanTree, String procedureSha256, Instant now, String buildSha256,
                          String scriptsSha256, String jdk, String invokingScript, int minimumGeneration, String sourcesSha256,
                          String buildSourcesSha256) {
    }

    /** An authorizing verdict carries the exact admitted record bytes, their digest and (guest side) the admitted medium. */
    public record Verdict(boolean authorized, String detail, Map<String, String> record, byte[] recordBytes, String recordSha256,
                          OwnerDigestChannel.Medium medium, byte[] scheduleBytes, EvidenceSchedule.Schedule schedule) {
        static Verdict refuse(String why) {
            return new Verdict(false, "PERSISTENT PREPARATION GUARD: REFUSED. " + why, Map.of(), null, null, null, null, null);
        }

        /** D4-44 CP-02: this verdict with its admitted schedule (bound by {@link EvidenceSchedule#bindingProblem}). */
        public Verdict withSchedule(byte[] bytes) {
            if (!authorized) {
                return this;
            }
            String why = EvidenceSchedule.bindingProblem(bytes, record);
            if (why != null) {
                return refuse(why);
            }
            return new Verdict(true, detail + "; schedule " + ((EvidenceSchedule.Schedule) EvidenceSchedule.parse(bytes)).id() + " sha256 "
                    + sha256(bytes), record, recordBytes, recordSha256, medium, bytes.clone(), (EvidenceSchedule.Schedule) EvidenceSchedule.parse(bytes));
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

    /**
     * D4-42 FC-05: digest of a directory tree: SHA-256 of the sorted lines {@code <relative/path> TAB <sha256> LF} of every
     * regular file. Any link, reparse point or unreadable entry yields "unreadable" (never a partial digest).
     */
    public static String treeSha256(Path root) {
        try {
            if (root == null || !Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
                return "unreadable";
            }
            java.util.TreeMap<String, String> lines = new java.util.TreeMap<>();
            try (var walk = Files.walk(root)) {
                for (Path f : walk.toList()) {
                    if (Files.isSymbolicLink(f) || Files.readAttributes(f, java.nio.file.attribute.BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isOther()) {
                        return "unreadable";
                    }
                    if (Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) {
                        lines.put(root.relativize(f).toString().replace('\\', '/'), sha256(Files.readAllBytes(f)));
                    }
                }
            }
            StringBuilder b = new StringBuilder();
            lines.forEach((k, v) -> b.append(k).append("\t").append(v).append("\n"));
            return sha256(b.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return "unreadable";
        }
    }

    /** The class tree this guard was loaded from (a directory), or null. */
    public static Path loadedClassTree() {
        try {
            Path p = Path.of(PersistentGuard.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) ? p.toRealPath() : null;
        } catch (Exception e) {
            return null;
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

    /** Pure evaluation of a text record without a medium (host side; the self-check). */
    public static Verdict evaluate(String recordText, String approvedDigest, String channel, boolean au9Context, boolean shakedownContext,
                                   Request rq) {
        return evaluate(recordText == null ? null : recordText.getBytes(StandardCharsets.UTF_8), approvedDigest, channel, au9Context,
                shakedownContext, rq, null);
    }

    /**
     * D4-43 CP-04: the binding of an admitted authority medium to the record and the request; null when bound. Pure.
     * {@code record}: the checkout's exact record bytes; {@code r}: their parsed values.
     */
    public static String mediumProblem(OwnerDigestChannel.Medium m, byte[] record, String digest, Map<String, String> r, Request rq) {
        if (m == null) {
            return "a guest-side recorder requires exactly one admitted authority medium";
        }
        Map<String, String> d = m.descriptor();
        if (!java.util.Arrays.equals(m.record(), record)) {
            return "record-to-medium substitution: the checkout's record is not byte-identical to the medium's record";
        }
        if (!digest.equals(d.get("record_sha256"))) {
            return "wrong record digest on the authority medium";
        }
        if (!r.get("record").equals(d.get("record"))) {
            return "the authority medium is for record " + d.get("record") + ", not " + r.get("record");
        }
        if (!r.get("generation").equals(d.get("generation"))) {
            return "the authority medium carries generation " + d.get("generation") + ", the record " + r.get("generation");
        }
        if (!r.get("stage").equals(d.get("stage"))) {
            return "the authority medium is for stage " + d.get("stage") + ", the record is stage " + r.get("stage");
        }
        if (rq.guest() == null || !rq.guest().equals(d.get("guest"))) {
            return "the authority medium is for guest " + d.get("guest") + ", not " + rq.guest();
        }
        if (!d.get("guest_machine").equals(rq.machineSha256())) {
            return "the authority medium names another enrolled machine";
        }
        if (!r.get("valid_until").equals(d.get("valid_until"))) {
            return "the authority medium's expiry differs from the record's";
        }
        return null;
    }

    /** Pure evaluation (the self-check drives it with synthetic records only). */
    public static Verdict evaluate(byte[] recordBytes, String approvedDigest, String channel, boolean au9Context, boolean shakedownContext,
                                   Request rq, OwnerDigestChannel.Medium medium) {
        if (channel == null || channel.isBlank() || channel.equals("environment")) {
            return Verdict.refuse("no independent owner digest channel (the approved digest is never taken from the caller)");
        }
        if (recordBytes == null) {
            return Verdict.refuse("record " + RECORD + " is absent: persistent preparation NOT AUTHORIZED");
        }
        if (au9Context || shakedownContext) {
            return Verdict.refuse("an AU-9 or shakedown authority context is present; persistent preparation never shares it");
        }
        String recordText;
        try {
            recordText = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(recordBytes)).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            return Verdict.refuse("the record is not well-formed UTF-8");
        }
        String digest = sha256(recordBytes);
        if (approvedDigest == null || !approvedDigest.strip().equals(digest)) {
            return Verdict.refuse("the owner-approved digest from " + channel + " does not equal the SHA-256 of the record (" + digest + ")");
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
        if (!r.get("generation").matches("[1-9][0-9]{0,5}")) {
            return Verdict.refuse("generation must be a positive integer");
        }
        if (Integer.parseInt(r.get("generation")) < rq.minimumGeneration()) {
            return Verdict.refuse("stale authorization generation " + r.get("generation") + ": this machine already admitted generation "
                    + rq.minimumGeneration());
        }
        if (!COMMIT.matcher(r.get("implementation_commit")).matches() || !SHA.matcher(r.get("procedure_sha256")).matches()
                || !SHA.matcher(r.get("host_machine_sha256")).matches() || !SHA.matcher(r.get("build_sha256")).matches()
                || !SHA.matcher(r.get("scripts_sha256")).matches() || !r.get("jdk").matches("[0-9][0-9.+a-zA-Z-]{0,40}")
                || !(SHA.matcher(r.get("schedule_sha256")).matches() || r.get("schedule_sha256").equals(EMPTY_EVIDENCE_CONTRACT))) {
            return Verdict.refuse("implementation commit, procedure, build, scripts, schedule or host digest, or JDK version malformed");
        }
        String stage = r.get("stage");
        if (!stage.equals("provision") && !stage.equals("record")) {
            return Verdict.refuse("stage must be provision or record");
        }
        // D4-45 CP-04: the provision stage carries exactly the empty evidence contract; the record stage never does.
        if (stage.equals("provision") != r.get("schedule_sha256").equals(EMPTY_EVIDENCE_CONTRACT)) {
            return Verdict.refuse(stage.equals("provision")
                    ? "stage=provision carries the empty evidence contract schedule_sha256=" + EMPTY_EVIDENCE_CONTRACT + " (an evidence schedule grants recording)"
                    : "stage=record requires an authenticated evidence schedule (schedule_sha256=" + EMPTY_EVIDENCE_CONTRACT + " is the provision contract)");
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
        List<String> schedules = r.get("schedules").equals("none") ? List.of() : List.of(r.get("schedules").split(","));
        List<String> operations = List.of(r.get("operations").split(","));
        if (stage.equals("provision") && (!schedules.isEmpty() || !PROVISION_OPERATIONS.containsAll(operations)
                || guests.values().stream().anyMatch(g -> !g[4].equals("unprovisioned")))) {
            return Verdict.refuse("stage=provision admits only schedules=none, operations within " + new java.util.TreeSet<>(PROVISION_OPERATIONS)
                    + " and unprovisioned guests (enrolment precedes any recording)");
        }
        if (stage.equals("record") && (schedules.isEmpty() || !RECORD_OPERATIONS.containsAll(operations))) {
            return Verdict.refuse("stage=record admits named schedules and operations within " + new java.util.TreeSet<>(RECORD_OPERATIONS));
        }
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
        // D4-45 CP-04 (GAS-P4-034): one rule. A host step never records, so it may be requested without a schedule (a
        // named one must be the record's); a guest-side recorder always names its schedule.
        boolean scheduleFree = rq.schedule() == null && rq.hostSide();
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
        if (!r.get("build_sha256").equals(rq.buildSha256())) {
            return Verdict.refuse("the executing guard classes (" + rq.buildSha256() + ") are not the approved build");
        }
        if (!r.get("scripts_sha256").equals(rq.scriptsSha256())) {
            return Verdict.refuse("the gateb/vm scripts (" + rq.scriptsSha256() + ") are not the approved scripts");
        }
        if (rq.sourcesSha256() == null || !SHA.matcher(rq.sourcesSha256()).matches() || !rq.sourcesSha256().equals(rq.buildSourcesSha256())) {
            return Verdict.refuse("stale compiled artifact: the executing classes were not built from the checkout's gateb/src (stamp "
                    + rq.buildSourcesSha256() + ", sources " + rq.sourcesSha256() + ")");
        }
        if (!r.get("jdk").equals(rq.jdk())) {
            return Verdict.refuse("the executing JDK " + rq.jdk() + " is not the approved " + r.get("jdk"));
        }
        if (rq.hostSide() && (rq.invokingScript() == null || !rq.invokingScript().matches("gateb/vm/[A-Za-z0-9._-]+\\.ps1"))) {
            return Verdict.refuse("a host operation must be invoked by a script of the bound gateb/vm tree (invoked by "
                    + rq.invokingScript() + ")");
        }
        if (!rq.hostSide() && stage.equals("provision")) {
            return Verdict.refuse("stage=provision admits no guest-side recorder (enrolment precedes recording)");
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
            String m = mediumProblem(medium, recordBytes, digest, r, rq);
            if (m != null) {
                return Verdict.refuse(m);
            }
        }
        return new Verdict(true, "PERSISTENT PREPARATION AUTHORIZED by " + r.get("record") + " generation " + r.get("generation") + " ("
                + r.get("owner_decision") + ") for " + rq.schedule() + "/" + rq.operation() + "; record sha256 " + digest
                + (medium == null ? "" : "; medium descriptor sha256 " + medium.descriptorSha256()) + "; results labelled " + CLASSIFICATION,
                Map.copyOf(r), recordBytes.clone(), digest, rq.hostSide() ? null : medium, null, null);
    }

    /** Reads the real record, variable and context; {@code rq} carries the requested scope and observed identities. */
    public static Verdict evaluate(Path repositoryRoot, Request rq) {
        if (System.getenv(ENV) != null) {
            return Verdict.refuse(ENV + " is set: the approved digest is never taken from the caller's environment (D4-42 FC-05)");
        }
        return evaluate(repositoryRoot, rq, rq.hostSide() ? OwnerDigestChannel.host() : OwnerDigestChannel.guest());
    }

    /**
     * D4-45 CP-04/CP-06: the real-path composition after the owner channel was read once: the record bytes, the AU-9 and
     * shakedown context, the pure evaluation, then the stage's evidence contract (provision: none and no schedule file;
     * record: the digest-bound schedule). Production passes the real reading; the selfcheck passes a manufactured one
     * (the only replaced external effect).
     */
    public static Verdict evaluate(Path repositoryRoot, Request rq, OwnerDigestChannel.Reading reading) {
        Path record = repositoryRoot.resolve(RECORD);
        byte[] bytes;
        try {
            // D4-43 CP-04: one read of the raw bytes; every later use takes them from the verdict.
            bytes = Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(record) : null;
        } catch (IOException e) {
            return Verdict.refuse("record unreadable: " + e.getClass().getSimpleName());
        }
        boolean au9 = System.getenv(Au9Guard.ENV) != null || Files.exists(repositoryRoot.resolve(Au9Guard.RECORD));
        boolean shakedown = System.getenv(ShakedownGuard.ENV) != null;
        if (reading == null || reading.digest() == null) {
            return Verdict.refuse("owner digest channel " + (reading == null ? "none" : reading.channel() + " unavailable: " + reading.detail()));
        }
        Verdict v = evaluate(bytes, reading.digest(), reading.channel(), au9, shakedown, rq, reading.medium());
        if (!v.authorized()) {
            return v;
        }
        // D4-44 CP-02: the approved schedule, read once. D4-45 CP-04: a provision-stage record has the empty evidence
        // contract and no schedule may be present (an inserted contract would add recording authority).
        Path schedule = repositoryRoot.resolve(EvidenceSchedule.FILE);
        try {
            if (v.record().get("stage").equals("provision")) {
                return Files.exists(schedule, LinkOption.NOFOLLOW_LINKS)
                        ? Verdict.refuse("stage=provision admits no evidence schedule, but " + EvidenceSchedule.FILE + " is present (inserted recording authority)")
                        : v;
            }
            byte[] sb = Files.isRegularFile(schedule, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(schedule) : null;
            return v.withSchedule(sb);
        } catch (IOException e) {
            return Verdict.refuse("schedule unreadable: " + e.getClass().getSimpleName());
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
        return System.getenv(ENV) != null || Files.exists(repositoryRoot.resolve(RECORD), LinkOption.NOFOLLOW_LINKS)
                || Files.exists(repositoryRoot.resolve(EvidenceSchedule.FILE), LinkOption.NOFOLLOW_LINKS);
    }
}
