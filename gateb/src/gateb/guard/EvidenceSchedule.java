package gateb.guard;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-44 CP-02 (D4-43-IR-02): the authenticated expected-evidence schedule and retention contract of a Gate B
 * persistent preparation authority. Pure (no I/O); the self-check drives it with SYNTHETIC schedules and manufactured
 * evidence trees only.
 * <p>
 * <b>Representation.</b> An independently digest-bound companion document {@value #FILE}. The authority record names
 * its SHA-256 ({@code schedule_sha256}, a required record key), and the record's own digest is the owner-approved value
 * read from the owner channel; so the schedule is approved by the owner through the existing record mechanism and is
 * never determined by the operator invoking recording, export or cleanup. A record without {@code schedule_sha256}
 * (every record before D4-44) is refused as malformed: no implicit default makes it operative.
 * <p>
 * <b>Serialization.</b> UTF-8, LF line ends, no comment, blank or carriage-return; the header keys of {@link #HEADER}
 * in that order, then {@code guest=}, {@code case=} and {@code deferral=} lines, each group strictly ascending by its
 * identity. The parsed schedule is re-serialized and must reproduce the bytes exactly, so one schedule has one byte
 * form and one digest. Duplicate, unknown, unordered or conflicting identities are refused.
 * <p>
 * <b>Population.</b> {@code case=<id>|<schedule>|<guest>|<recorder>|<max attempts>|<phases>|<members>|<obligation>}. The
 * evidence of a schedule lies on the guest's evidence volume under {@code <schedule id>/<case>/a<N>/} (attempt N): one
 * {@code ADMISSION-<phase>.txt} per admitted phase (written by the common admission boundary, never by a recorder),
 * the required {@code members}, a {@code STATUS} written when the recorder ends (absent: the attempt is INTERRUPTED),
 * and optional diagnostic material under {@code diag/} (never required, never a substitute for a member). Unknown
 * future bytes are not hashed in advance: the identities and completeness rules are, and the bytes are verified by the
 * export manifests and the retention receipt.
 * <p>
 * <b>Attempts.</b> Attempts of a case are numbered 1..K without a gap (K at most the case's maximum). Every attempt
 * before the last is adverse (FAILED, INVALID, INCONCLUSIVE or INTERRUPTED) and is preserved; a further attempt after
 * a COMPLETE one is refused. A retry is the next attempt; a resume is the next attempt that names the interrupted one it
 * resumes ({@code RESUMES=a<N-1>}). A deferral exists only as a {@code deferral=<case>|<from attempt>|<owner decision>}
 * line of the schedule (so an amendment needs a successor record and schedule); it is classified {@value #DEFERRED}.
 * A recorder never records a deferral. A successor schedule ({@code supersedes=<id>:<sha256>}) is refused: successor
 * continuation is deferred (D4-45D).
 * <p>
 * <b>Retention.</b> The schedule names the approved {@code retention_destination} (outside the workspace) and the
 * receipt model: {@code owner-channel} (a receipt whose SHA-256 the owner sets in {@value #RETENTION_VARIABLE} after
 * verifying the retained bytes) or {@code git:<owner>/<repository>} (the same, and the receipt is also present
 * byte-identically in a named commit of that repository). A receipt the builder writes is not independent: without the
 * owner's digest it is refused whatever digests it contains.
 * <p>
 * <b>D4-45 CP-02/CP-05 simplification.</b>
 * <ul>
 *   <li><b>Single generation.</b> Cross-generation successor continuation is DEFERRED (D4-45D): a schedule naming
 *       {@code supersedes} other than {@code none}, or {@code reconciled_cleanup_ledger} other than {@code none}, is
 *       refused at binding, so nothing records, exports or deletes under it. Earlier evidence is therefore never
 *       concealed by a new authorization (export also refuses another schedule's directory on the volume and host
 *       registrations under another schedule or record).</li>
 *   <li><b>Durable launch registration.</b> Before a guest is started for {@code record} or {@code resume}, the host
 *       appends a {@code LAUNCHED} line to its authority ledger naming exactly the scheduled attempts that may run
 *       ({@link #registrationProblem}, {@link #launchLine}). Export requires every evidence attempt to be registered and
 *       classifies a registered attempt without guest evidence as {@value #UNRESOLVED} (never erased).</li>
 *   <li><b>Export provenance.</b> Every admission field is compared with the admitted record, schedule and host
 *       ledger, including {@code BUILD_SHA256}, {@code SCRIPTS_SHA256} and {@code JDK}; any admission-shaped member that
 *       is not a phase of the case is refused.</li>
 *   <li><b>Retention and deletion.</b> The receipt ({@value #RECEIPT_SCHEMA}) names the explicit mode, the guests and
 *       VM GUIDs, the destination volume and EVERY retained member with its digest; the deletion plan
 *       ({@value #PLAN_SCHEMA}) is derived from it and is the only deletion scope. The git-backed receipt model is
 *       refused (remote durability is not verifiable by this verifier; deferred).</li>
 * </ul>
 */
public final class EvidenceSchedule {

    public static final String FILE = "gateb/PERSISTENT-SCHEDULE.authorization";
    public static final String SCHEMA = "gateb-evidence-schedule/1";
    public static final String RECEIPT_SCHEMA = "gateb-retention-receipt/2";
    /** D4-45 CP-05: the immutable deletion plan. */
    public static final String PLAN_SCHEMA = "gateb-cleanup-plan/1";
    /** D4-45 CP-02: a registered launch without guest evidence. */
    public static final String UNRESOLVED = "UNRESOLVED-NO-GUEST-EVIDENCE";
    /** The owner-set repository variable holding the approved retention-receipt digest. */
    public static final String RETENTION_VARIABLE = "GAS_GATEB_RETENTION_APPROVED";
    public static final String DEFERRED = "DEFERRED — NOT EXECUTION CREDIT";
    /** The receipt path inside a git-backed retention repository. */
    public static final String GIT_RECEIPT_DIR = "gateb/retention";
    public static final List<String> HEADER = List.of("schema", "schedule", "record", "generation", "execution_baseline", "supersedes",
            "retention_destination", "retention_receipt", "reconciled_cleanup_ledger");
    public static final Set<String> STATUSES = Set.of("COMPLETE", "FAILED", "INVALID", "INCONCLUSIVE");
    /** The evidence-bearing recorders (each admitted through PersistentRequests.admit). */
    public static final Set<String> RECORDERS = Set.of("gateb.identity.VmIdentityRecord", "gateb.identity.VmVhRecord", "gateb.maint.FreezeCli",
            "gateb.run.VhProbe");
    public static final Set<String> TEXT = Set.of(".txt", ".log", ".json", ".csv", ".properties");
    /** Keys of an admission file, in order. */
    public static final List<String> ADMISSION_KEYS = List.of("SCHEDULE", "SCHEDULE_SHA256", "CASE", "ATTEMPT", "PHASE", "OPERATION", "RESUMES",
            "RECORDER", "GUEST", "GUEST_MACHINE", "AUTHORITY", "GENERATION", "RECORD_SHA256", "MEDIUM_DESCRIPTOR_SHA256", "BASELINE",
            "BUILD_SHA256", "SCRIPTS_SHA256", "JDK", "AT");

    static final Pattern ID = Pattern.compile("SC-[0-9]{2,3}");
    static final Pattern CASE = Pattern.compile("[a-z0-9][a-z0-9-]{1,40}");
    static final Pattern PHASE = Pattern.compile("[a-z][a-z0-9-]{0,30}");
    static final Pattern MEMBER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,80}");
    static final Pattern GUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");
    static final Pattern COMMIT = Pattern.compile("[0-9a-f]{40}");
    static final Pattern GUEST_NAME = Pattern.compile("GAS-GateB-[A-Za-z0-9-]+");
    static final Pattern DESTINATION = Pattern.compile("([A-Za-z]:|\\\\\\\\[A-Za-z0-9._-]+\\\\[A-Za-z0-9$._-]+)(\\\\[A-Za-z0-9 ._-]+)+");
    static final Pattern REPOSITORY = Pattern.compile("git:([A-Za-z0-9-]+/[A-Za-z0-9._-]+)");
    static final Pattern ATTEMPT_DIR = Pattern.compile("a([1-9][0-9]?)");
    static final Pattern RECORDING = Pattern.compile("([a-z0-9][a-z0-9-]{1,40})/a([1-9][0-9]?)/([a-z][a-z0-9-]{0,30})(?:\\+resumes=a([1-9][0-9]?))?");

    public record Guest(String name, String vmGuid, String machine) {
    }

    public record Phase(String name, String operation) {
    }

    public record Case(String id, String schedule, String guest, String recorder, int maxAttempts, List<Phase> phases, List<String> members,
                       boolean sanitized) {
        String line() {
            StringBuilder p = new StringBuilder();
            for (Phase ph : phases) {
                p.append(p.isEmpty() ? "" : "+").append(ph.name()).append(':').append(ph.operation());
            }
            return id + "|" + schedule + "|" + guest + "|" + recorder + "|" + maxAttempts + "|" + p + "|" + String.join("+", members) + "|"
                    + (sanitized ? "raw+sanitized" : "raw");
        }
    }

    public record Deferral(String caseId, int fromAttempt, String decision) {
    }

    public record Schedule(Map<String, String> header, Map<String, Guest> guests, Map<String, Case> cases, Map<String, Deferral> deferrals,
                           String sha256) {
        public String id() {
            return header.get("schedule");
        }

        public String generation() {
            return header.get("generation");
        }
    }

    /** A requested recording: {@code <case>/a<N>/<phase>[+resumes=a<M>]}. */
    public record Recording(String caseId, int attempt, String phase, int resumes) {
        public String attemptPath(String scheduleId) {
            return scheduleId + "/" + caseId + "/a" + attempt;
        }
    }

    /** Result of a population verification: problems (empty when complete) and the classification of every attempt. */
    public record Population(List<String> problems, Map<String, String> cases, Map<String, String> attempts) {
    }

    private EvidenceSchedule() {
    }

    // ---- parsing ----------------------------------------------------------------------------------------------------

    static String decode(byte[] b) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    /** Parses a schedule; a String is the refusal reason. */
    public static Object parse(byte[] bytes) {
        if (bytes == null) {
            return "missing authenticated schedule " + FILE;
        }
        String text = decode(bytes);
        if (text == null) {
            return "the schedule is not well-formed UTF-8";
        }
        if (text.isEmpty() || !text.endsWith("\n") || text.contains("\r")) {
            return "the schedule is not in canonical form (LF line ends, final LF, no carriage return)";
        }
        String[] lines = text.substring(0, text.length() - 1).split("\n", -1);
        if (lines.length < HEADER.size()) {
            return "the schedule header is incomplete";
        }
        Map<String, String> h = new LinkedHashMap<>();
        for (int i = 0; i < HEADER.size(); i++) {
            String k = HEADER.get(i);
            if (!lines[i].startsWith(k + "=")) {
                return "schedule header line " + (i + 1) + " must be " + k + "= (fixed order)";
            }
            h.put(k, lines[i].substring(k.length() + 1));
        }
        if (!h.get("schema").equals(SCHEMA)) {
            return "unknown schedule schema " + h.get("schema");
        }
        if (!ID.matcher(h.get("schedule")).matches() || !h.get("record").matches("PV-[0-9]{2,3}") || !h.get("generation").matches("[1-9][0-9]{0,5}")
                || !COMMIT.matcher(h.get("execution_baseline")).matches()) {
            return "schedule, record, generation or execution baseline identity malformed";
        }
        if (!h.get("supersedes").equals("none") && !h.get("supersedes").matches("SC-[0-9]{2,3}:[0-9a-f]{64}")) {
            return "supersedes must be none or <schedule id>:<sha256>";
        }
        String dest = h.get("retention_destination");
        if (!DESTINATION.matcher(dest).matches() || dest.contains("..") || dest.toLowerCase(java.util.Locale.ROOT).startsWith("f:\\gas-gateb")) {
            return "retention destination " + dest + " is not an absolute path outside the workspace";
        }
        if (!h.get("retention_receipt").equals("owner-channel") && !REPOSITORY.matcher(h.get("retention_receipt")).matches()) {
            return "retention_receipt must be owner-channel or git:<owner>/<repository>";
        }
        if (!h.get("reconciled_cleanup_ledger").equals("none") && !SHA.matcher(h.get("reconciled_cleanup_ledger")).matches()) {
            return "reconciled_cleanup_ledger must be none or a SHA-256";
        }
        Map<String, Guest> guests = new TreeMap<>();
        Map<String, Case> cases = new TreeMap<>();
        Map<String, Deferral> deferrals = new TreeMap<>();
        int group = 0;
        String previous = null;
        for (int i = HEADER.size(); i < lines.length; i++) {
            String l = lines[i];
            int eq = l.indexOf('=');
            String k = eq < 0 ? l : l.substring(0, eq);
            int g = switch (k) {
                case "guest" -> 1;
                case "case" -> 2;
                case "deferral" -> 3;
                default -> -1;
            };
            if (g < 0) {
                return "unknown or malformed schedule line: " + l;
            }
            if (g < group) {
                return "schedule lines out of canonical order at: " + l;
            }
            if (g > group) {
                previous = null;
                group = g;
            }
            String[] f = l.substring(eq + 1).split("\\|", -1);
            String id = f[0];
            if (previous != null && id.equals(previous)) {
                return "duplicate " + k + " identity " + id;
            }
            if (previous != null && id.compareTo(previous) < 0) {
                return "schedule " + k + " lines are not in ascending identity order at " + id;
            }
            previous = id;
            switch (k) {
                case "guest" -> {
                    if (f.length != 3 || !GUEST_NAME.matcher(f[0]).matches() || !GUID.matcher(f[1]).matches() || !SHA.matcher(f[2]).matches()) {
                        return "guest line malformed (name|vm guid|enrolled machine sha256): " + l;
                    }
                    for (Guest o : guests.values()) {
                        if (o.vmGuid().equals(f[1]) || o.machine().equals(f[2])) {
                            return "conflicting guest identities: " + o.name() + " and " + f[0] + " share a VM GUID or machine";
                        }
                    }
                    guests.put(f[0], new Guest(f[0], f[1], f[2]));
                }
                case "case" -> {
                    Object c = parseCase(f, guests);
                    if (c instanceof String why) {
                        return why + ": " + l;
                    }
                    cases.put(id, (Case) c);
                }
                default -> {
                    if (f.length != 3 || !cases.containsKey(f[0]) || !f[1].matches("[1-9][0-9]?") || !f[2].matches("D4-[0-9]{2,3}")) {
                        return "deferral line malformed or names no scheduled case (case|from attempt|owner decision): " + l;
                    }
                    if (Integer.parseInt(f[1]) > cases.get(f[0]).maxAttempts()) {
                        return "deferral of " + f[0] + " from attempt " + f[1] + " exceeds its maximum attempts";
                    }
                    deferrals.put(f[0], new Deferral(f[0], Integer.parseInt(f[1]), f[2]));
                }
            }
        }
        if (cases.isEmpty()) {
            return "empty evidence population: the schedule names no case";
        }
        for (Case c : cases.values()) {
            if (!guests.containsKey(c.guest())) {
                return "case " + c.id() + " names guest " + c.guest() + ", which the schedule does not identify";
            }
        }
        Schedule s = new Schedule(h, guests, cases, deferrals, PersistentGuard.sha256(bytes));
        if (!serialize(s).equals(text)) {
            return "the schedule is not in canonical serialization";
        }
        return s;
    }

    private static Object parseCase(String[] f, Map<String, Guest> guests) {
        if (f.length != 8) {
            return "case line must have 8 fields";
        }
        if (!CASE.matcher(f[0]).matches() || !PersistentGuard.SCHEDULES.contains(f[1]) || !RECORDERS.contains(f[3]) || !f[4].matches("[1-9]")) {
            return "case identity, schedule, recorder or maximum attempts invalid";
        }
        List<Phase> phases = new ArrayList<>();
        Set<String> names = new TreeSet<>();
        for (String p : f[5].split("\\+", -1)) {
            String[] np = p.split(":", -1);
            if (np.length != 2 || !PHASE.matcher(np[0]).matches() || !(np[1].equals("record") || np[1].equals("resume")) || !names.add(np[0])) {
                return "case phases malformed or duplicated (name:record|resume joined by +)";
            }
            phases.add(new Phase(np[0], np[1]));
        }
        List<String> members = new ArrayList<>();
        for (String m : f[6].split("\\+", -1)) {
            if (!MEMBER.matcher(m).matches() || m.equals("STATUS") || m.startsWith("ADMISSION-") || m.equals("diag") || members.contains(m)) {
                return "case members malformed, reserved or duplicated";
            }
            members.add(m);
        }
        if (!f[7].equals("raw") && !f[7].equals("raw+sanitized")) {
            return "case obligation must be raw or raw+sanitized";
        }
        return new Case(f[0], f[1], f[2], f[3], Integer.parseInt(f[4]), List.copyOf(phases), List.copyOf(members), f[7].equals("raw+sanitized"));
    }

    /** The canonical serialization. */
    public static String serialize(Schedule s) {
        StringBuilder b = new StringBuilder();
        for (String k : HEADER) {
            b.append(k).append('=').append(s.header().get(k)).append('\n');
        }
        for (Guest g : s.guests().values()) {
            b.append("guest=").append(g.name()).append('|').append(g.vmGuid()).append('|').append(g.machine()).append('\n');
        }
        for (Case c : s.cases().values()) {
            b.append("case=").append(c.line()).append('\n');
        }
        for (Deferral d : s.deferrals().values()) {
            b.append("deferral=").append(d.caseId()).append('|').append(d.fromAttempt()).append('|').append(d.decision()).append('\n');
        }
        return b.toString();
    }

    // ---- binding to the admitted authority record --------------------------------------------------------------------

    /**
     * The schedule's binding to the admitted record (null when bound): its digest is the record's schedule_sha256; it
     * names the record, generation and implementation commit; every guest is the record's enrolled guest; every case's
     * schedule and phase operations are within the record's scope; and no deferred mechanism (supersession,
     * cleanup reconciliation, git-backed retention) is named.
     */
    public static String bindingProblem(byte[] bytes, Map<String, String> record) {
        Object p = parse(bytes);
        if (p instanceof String why) {
            return why;
        }
        Schedule s = (Schedule) p;
        if (!s.sha256().equals(record.get("schedule_sha256"))) {
            return "schedule digest mismatch: the record approves " + record.get("schedule_sha256") + ", the schedule is " + s.sha256();
        }
        if (!s.header().get("record").equals(record.get("record")) || !s.generation().equals(record.get("generation"))) {
            return "the schedule is for " + s.header().get("record") + " generation " + s.generation() + ", not the admitted record";
        }
        if (!s.header().get("execution_baseline").equals(record.get("implementation_commit"))) {
            return "the schedule's execution baseline is not the record's implementation commit";
        }
        Map<String, String> enrolled = new LinkedHashMap<>();
        for (String g : record.getOrDefault("guests", "").split(",")) {
            String[] f = g.split(":");
            if (f.length == 6) {
                enrolled.put(f[0], f[5]);
            }
        }
        for (Guest g : s.guests().values()) {
            if (!g.machine().equals(enrolled.get(g.name()))) {
                return "schedule guest " + g.name() + " is not the record's enrolled guest machine";
            }
        }
        List<String> schedules = List.of(record.getOrDefault("schedules", "none").split(","));
        List<String> operations = List.of(record.getOrDefault("operations", "").split(","));
        for (Case c : s.cases().values()) {
            if (!schedules.contains(c.schedule())) {
                return "case " + c.id() + " schedule " + c.schedule() + " is outside the record's schedules";
            }
            for (Phase ph : c.phases()) {
                if (!operations.contains(ph.operation())) {
                    return "case " + c.id() + " phase " + ph.name() + " operation " + ph.operation() + " is outside the record's operations";
                }
            }
        }
        // D4-45 CP-02 (D4-45D): successor continuation and cleanup reconciliation are deferred; refused, never implied.
        if (!s.header().get("supersedes").equals("none")) {
            return "unsupported successor continuation: schedule " + s.id() + " supersedes " + s.header().get("supersedes")
                    + "; cross-generation continuation is DEFERRED (D4-45D) and nothing records, exports or deletes under it";
        }
        if (!s.header().get("reconciled_cleanup_ledger").equals("none")) {
            return "unsupported cleanup reconciliation: reconciled_cleanup_ledger must be none (interrupted-cleanup reconciliation is DEFERRED)";
        }
        if (s.header().get("retention_receipt").startsWith("git:")) {
            return "unsupported retention model " + s.header().get("retention_receipt") + ": remote Git durability is not verifiable by this verifier"
                    + " (DEFERRED); only owner-channel with byte verification at the destination is supported";
        }
        return null;
    }

    // ---- recorder admission -----------------------------------------------------------------------------------------

    public static Object parseRecording(String text) {
        if (text == null) {
            return "no recording identity (GAS_GATEB_RECORDING=<case>/a<N>/<phase>[+resumes=a<N-1>]): an evidence-bearing recorder records "
                    + "only a scheduled recording";
        }
        Matcher m = RECORDING.matcher(text);
        if (!m.matches()) {
            return "recording identity malformed: " + text;
        }
        return new Recording(m.group(1), Integer.parseInt(m.group(2)), m.group(3), m.group(4) == null ? 0 : Integer.parseInt(m.group(4)));
    }

    /**
     * Admission of a guest-side recorder against the schedule (null when admitted). {@code current}: names present in
     * the requested attempt directory (empty when absent); {@code previous}: names in attempt N-1 (null when absent);
     * {@code previousStatus}: the STATUS value of attempt N-1 (null when it has none).
     */
    public static String admissionProblem(Schedule s, Recording r, String schedule, String operation, String guest, String machine, String recorder,
                                          Set<String> current, Set<String> previous, String previousStatus) {
        Case c = s.cases().get(r.caseId());
        if (c == null) {
            return "case " + r.caseId() + " is not scheduled by " + s.id();
        }
        if (!c.schedule().equals(schedule)) {
            return "case " + c.id() + " belongs to schedule " + c.schedule() + ", not " + schedule;
        }
        if (!c.guest().equals(guest)) {
            return "case " + c.id() + " is scheduled for guest " + c.guest() + ", not " + guest;
        }
        Guest g = s.guests().get(guest);
        if (g == null || !g.machine().equals(machine)) {
            return "this machine is not the schedule's enrolled guest " + guest;
        }
        if (!c.recorder().equals(recorder)) {
            return "recorder " + recorder + " is not the scheduled recorder " + c.recorder() + " of case " + c.id();
        }
        if (r.attempt() > c.maxAttempts()) {
            return "attempt " + r.attempt() + " exceeds the " + c.maxAttempts() + " attempts the schedule permits for " + c.id();
        }
        Deferral d = s.deferrals().get(c.id());
        if (d != null && r.attempt() >= d.fromAttempt()) {
            return "case " + c.id() + " is deferred by " + d.decision() + " from attempt " + d.fromAttempt() + "; nothing is recorded for it";
        }
        int idx = -1;
        for (int i = 0; i < c.phases().size(); i++) {
            if (c.phases().get(i).name().equals(r.phase())) {
                idx = i;
            }
        }
        if (idx < 0) {
            return "phase " + r.phase() + " is not a phase of case " + c.id();
        }
        if (!c.phases().get(idx).operation().equals(operation)) {
            return "phase " + r.phase() + " of " + c.id() + " is operation " + c.phases().get(idx).operation() + ", not " + operation;
        }
        if (current.contains("STATUS")) {
            return "attempt a" + r.attempt() + " of " + c.id() + " has ended; a new attempt has a new identity";
        }
        if (current.contains("ADMISSION-" + r.phase() + ".txt")) {
            return "duplicate recording identity: phase " + r.phase() + " of " + c.id() + "/a" + r.attempt() + " was already admitted";
        }
        if (idx > 0 && !current.contains("ADMISSION-" + c.phases().get(idx - 1).name() + ".txt")) {
            return "phase " + r.phase() + " requires the earlier phase " + c.phases().get(idx - 1).name() + " of the same attempt";
        }
        if (idx == 0 && !current.isEmpty()) {
            return "attempt a" + r.attempt() + " of " + c.id() + " already holds evidence; an attempt identity is never reused";
        }
        if (r.attempt() > 1 && (previous == null || !previous.contains("ADMISSION-" + c.phases().get(0).name() + ".txt"))) {
            return "missing required attempt: a" + (r.attempt() - 1) + " of " + c.id() + " was never admitted";
        }
        if (r.attempt() > 1 && "COMPLETE".equals(previousStatus)) {
            return "attempt a" + (r.attempt() - 1) + " of " + c.id() + " is COMPLETE; no further attempt is scheduled";
        }
        if (r.resumes() != 0 && (r.resumes() != r.attempt() - 1 || previousStatus != null || idx != 0)) {
            return "incorrect resume identity: a resume is the first phase of attempt N naming the interrupted attempt N-1";
        }
        return null;
    }

    /** The admission file text (one line of {@link #ADMISSION_KEYS}). */
    public static String admissionText(Map<String, String> values) {
        StringBuilder b = new StringBuilder("ADMISSION");
        for (String k : ADMISSION_KEYS) {
            String v = values.get(k);
            if (v == null || v.isEmpty() || v.contains(" ") || v.contains("\n")) {
                throw new IllegalArgumentException("admission value " + k + " missing or not a token");
            }
            b.append(' ').append(k).append('=').append(v);
        }
        return b.append('\n').toString();
    }

    static Map<String, String> parseAdmission(String text) {
        if (text == null || !text.startsWith("ADMISSION ") || !text.endsWith("\n") || text.indexOf('\n') != text.length() - 1) {
            return null;
        }
        String[] t = text.strip().split(" ");
        if (t.length != ADMISSION_KEYS.size() + 1) {
            return null;
        }
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < ADMISSION_KEYS.size(); i++) {
            if (!t[i + 1].startsWith(ADMISSION_KEYS.get(i) + "=")) {
                return null;
            }
            m.put(ADMISSION_KEYS.get(i), t[i + 1].substring(ADMISSION_KEYS.get(i).length() + 1));
        }
        return m;
    }

    // ---- export population ------------------------------------------------------------------------------------------

    /** Parsed {@code key=value} tokens of a host ledger line ({@code <timestamp> <TYPE> k=v ...}); first value wins. */
    static Map<String, String> tokens(String line) {
        Map<String, String> kv = new LinkedHashMap<>();
        String[] t = line.split(" ");
        if (t.length > 1) {
            kv.put("#type", t[1]);
        }
        for (String x : t) {
            int eq = x.indexOf('=');
            if (eq > 0) {
                kv.putIfAbsent(x.substring(0, eq), x.substring(eq + 1));
            }
        }
        return kv;
    }

    /**
     * Host ledger lines (Authority\attachments.txt) -> descriptor digests of media ATTACHED to {@code vmGuid} for exactly
     * this generation and record digest (a historical attachment of another generation or record is not applicable).
     */
    public static Set<String> applicableAttachments(List<String> ledger, String vmGuid, String generation, String recordSha) {
        Set<String> out = new TreeSet<>();
        for (String l : ledger) {
            Map<String, String> kv = tokens(l);
            if ("ATTACHED".equals(kv.get("#type")) && vmGuid.equals(kv.get("vm")) && generation.equals(kv.get("generation"))
                    && recordSha.equals(kv.get("record_sha256")) && kv.get("descriptor_sha256") != null && SHA.matcher(kv.get("descriptor_sha256")).matches()) {
                out.add(kv.get("descriptor_sha256"));
            }
        }
        return out;
    }

    private static final Pattern ATTEMPT_ID = Pattern.compile("([a-z0-9][a-z0-9-]{1,40})/a([1-9][0-9]?)");

    /** D4-45 CP-02: the LAUNCHED line the host appends, durably, before it starts a guest for record or resume. */
    public static String launchLine(Schedule s, Map<String, String> record, String recordSha, String guest, String vmGuid, String operation,
                                    List<String> attempts, String at) {
        return at + " LAUNCHED vm=" + vmGuid + " guest=" + guest + " generation=" + record.get("generation") + " record=" + record.get("record")
                + " record_sha256=" + recordSha + " schedule=" + s.id() + " schedule_sha256=" + s.sha256() + " operation=" + operation + " attempts="
                + String.join(",", attempts);
    }

    /**
     * The attempts registered by LAUNCHED lines for {@code vmGuid} under exactly this schedule and record, in ledger
     * order; problems receives every LAUNCHED line of this VM under another schedule or record (cross-generation
     * continuation is deferred, so such history blocks rather than disappears) and every malformed one.
     */
    public static List<String> registered(Schedule s, String recordSha, String vmGuid, List<String> ledger, List<String> problems) {
        List<String> out = new ArrayList<>();
        for (String l : ledger) {
            Map<String, String> kv = tokens(l);
            if (!"LAUNCHED".equals(kv.get("#type")) || !vmGuid.equals(kv.get("vm"))) {
                continue;
            }
            if (!s.sha256().equals(kv.get("schedule_sha256")) || !recordSha.equals(kv.get("record_sha256"))) {
                problems.add("host registration under another schedule or authority (" + kv.get("schedule") + " " + kv.get("schedule_sha256") + ", record "
                        + kv.get("record_sha256") + ") for VM " + vmGuid + ": cross-generation continuation is DEFERRED; that history is preserved and blocks");
                continue;
            }
            String list = kv.get("attempts");
            if (list == null || list.isEmpty()) {
                problems.add("malformed host registration: " + l);
                continue;
            }
            for (String a : list.split(",", -1)) {
                if (!ATTEMPT_ID.matcher(a).matches()) {
                    problems.add("malformed registered attempt " + a);
                } else if (out.contains(a)) {
                    problems.add("attempt " + a + " registered twice (an attempt identity is never reused)");
                } else {
                    out.add(a);
                }
            }
        }
        return out;
    }

    /** D4-45 CP-02: validity of a launch registration before it is written (null when valid). */
    public static String registrationProblem(Schedule s, String recordSha, String guest, String vmGuid, String operation, List<String> attempts,
                                             List<String> ledger) {
        if (!operation.equals("record") && !operation.equals("resume")) {
            return "only a record or resume start registers attempts";
        }
        Guest g = s.guests().get(guest);
        if (g == null || !g.vmGuid().equals(vmGuid)) {
            return "VM " + vmGuid + " is not the schedule's identified guest " + guest;
        }
        if (attempts.isEmpty()) {
            return "a record or resume start registers at least one scheduled attempt";
        }
        List<String> problems = new ArrayList<>();
        List<String> before = registered(s, recordSha, vmGuid, ledger, problems);
        if (!problems.isEmpty()) {
            return String.join("; ", problems);
        }
        List<String> seen = new ArrayList<>(before);
        for (String a : attempts) {
            Matcher m = ATTEMPT_ID.matcher(a);
            if (!m.matches()) {
                return "attempt identity malformed: " + a + " (<case>/a<N>)";
            }
            Case c = s.cases().get(m.group(1));
            int n = Integer.parseInt(m.group(2));
            if (c == null || !c.guest().equals(guest)) {
                return "case " + m.group(1) + " is not scheduled for " + guest;
            }
            if (n > c.maxAttempts()) {
                return a + " exceeds the " + c.maxAttempts() + " attempts the schedule permits";
            }
            Deferral d = s.deferrals().get(c.id());
            if (d != null && n >= d.fromAttempt()) {
                return c.id() + " is deferred by " + d.decision() + " from attempt " + d.fromAttempt();
            }
            if (seen.contains(a)) {
                return "attempt " + a + " is already registered (an attempt identity is never reused)";
            }
            if (n > 1 && !seen.contains(c.id() + "/a" + (n - 1))) {
                return "attempt " + a + " requires the registration of " + c.id() + "/a" + (n - 1) + " first";
            }
            seen.add(a);
        }
        return null;
    }

    static boolean text(String path) {
        int dot = path.lastIndexOf('.');
        return dot > 0 && TEXT.contains(path.substring(dot).toLowerCase(java.util.Locale.ROOT));
    }

    private static final Pattern TOKEN = Pattern.compile("\\b(SCHEDULE_SHA256|CASE|ATTEMPT|GENERATION|RECORD_SHA256|AUTHORITY)=(\\S+)");
    private static final Pattern RAW_ID = Pattern.compile("VALID (?!sha256:)\\S+");

    /**
     * D4-44 CP-02 / D4-45 CP-02 export completeness for one guest. {@code exact}: every file of the exported run
     * directory (relative path with '/', its bytes); {@code published}: the sanitized copy (null before publication);
     * {@code hostLedger}: the host authority ledger (attachments and LAUNCHED registrations). The population is the
     * schedule's: every case scheduled for {@code guest}, and every attempt registered for {@code vmGuid}. Pure.
     */
    public static Population population(Schedule s, Map<String, String> record, String recordSha, String guest, String vmGuid,
                                        List<String> hostLedger, Map<String, byte[]> exact, Map<String, byte[]> published) {
        List<String> problems = new ArrayList<>();
        Map<String, String> cases = new TreeMap<>();
        Map<String, String> attempts = new TreeMap<>();
        Map<String, Case> scope = new TreeMap<>();
        s.cases().values().stream().filter(c -> c.guest().equals(guest)).forEach(c -> scope.put(c.id(), c));
        Guest g = s.guests().get(guest);
        if (scope.isEmpty() || g == null) {
            problems.add("empty evidence population: schedule " + s.id() + " names no case for " + guest);
            return new Population(problems, cases, attempts);
        }
        if (!g.vmGuid().equals(vmGuid)) {
            problems.add("VM " + vmGuid + " is not the schedule's identified guest " + guest + " (" + g.vmGuid() + ")");
            return new Population(problems, cases, attempts);
        }
        Set<String> attached = applicableAttachments(hostLedger, vmGuid, record.get("generation"), recordSha);
        List<String> reg = registered(s, recordSha, vmGuid, hostLedger, problems);
        // case -> attempt -> files
        Map<String, Map<Integer, Map<String, byte[]>>> tree = new TreeMap<>();
        for (var e : exact.entrySet()) {
            String[] p = e.getKey().split("/", 3);
            if (p.length < 3 || !scope.containsKey(p[0]) || !ATTEMPT_DIR.matcher(p[1]).matches()) {
                problems.add("unexpected evidence path " + e.getKey() + " (not <scheduled case of " + guest + ">/a<N>/...)");
                continue;
            }
            String rest = p[2];
            if (!(rest.startsWith("diag/") && rest.substring(5).matches("[A-Za-z0-9._-]{1,80}"))
                    && (rest.contains("/") || !(MEMBER.matcher(rest).matches() || rest.equals("STATUS")))) {
                problems.add("unsafe or unexpected member name " + e.getKey());
                continue;
            }
            tree.computeIfAbsent(p[0], k -> new TreeMap<>()).computeIfAbsent(Integer.parseInt(p[1].substring(1)), k -> new TreeMap<>())
                    .put(rest, e.getValue());
        }
        for (String r : reg) {
            if (!scope.containsKey(r.split("/")[0])) {
                problems.add("registered attempt " + r + " is not a scheduled case of " + guest);
            }
        }
        for (Case c : scope.values()) {
            Map<Integer, Map<String, byte[]>> at = tree.getOrDefault(c.id(), Map.of());
            Deferral d = s.deferrals().get(c.id());
            int kEvidence = at.isEmpty() ? 0 : java.util.Collections.max(at.keySet());
            int k = kEvidence;
            for (String r : reg) {
                if (r.startsWith(c.id() + "/a")) {
                    k = Math.max(k, Integer.parseInt(r.substring(c.id().length() + 2)));
                }
            }
            if (k > c.maxAttempts()) {
                problems.add(c.id() + " has " + k + " attempts; the schedule permits " + c.maxAttempts());
            }
            if (d != null && k >= d.fromAttempt()) {
                problems.add(c.id() + "/a" + k + " was recorded or registered although the case is deferred from attempt " + d.fromAttempt());
            }
            String last = null;
            for (int n = 1; n <= k; n++) {
                String id = c.id() + "/a" + n;
                boolean isReg = reg.contains(id);
                String st;
                if (at.containsKey(n)) {
                    if (!isReg) {
                        problems.add("unregistered attempt " + id + ": no durable host launch registration precedes its evidence");
                    }
                    st = attempt(s, c, n, at.get(n), record, recordSha, g, attached, published, problems);
                } else if (isReg && n > kEvidence) {
                    st = UNRESOLVED;   // registered launch, no guest evidence: preserved as an unresolved attempt, never erased
                } else {
                    problems.add("missing required attempt: " + id + " is absent while a" + k + (isReg ? " is registered" : " exists")
                            + " (an adverse attempt is never omitted)");
                    st = isReg ? UNRESOLVED : "MISSING";
                }
                attempts.put(id, st);
                if (n < k && st.equals("COMPLETE")) {
                    problems.add("duplicate recording: " + id + " is COMPLETE and a further attempt a" + (n + 1) + " exists");
                }
                last = st;
            }
            if (k == 0) {
                if (d != null && d.fromAttempt() == 1) {
                    cases.put(c.id(), DEFERRED + " (" + d.decision() + ")");
                } else {
                    problems.add("missing planned recording: case " + c.id() + " (" + c.schedule() + ") has no attempt and no authorized deferral");
                }
            } else if ("COMPLETE".equals(last)) {
                cases.put(c.id(), "COMPLETE at a" + k + (k > 1 ? " (adverse attempts a1..a" + (k - 1) + " preserved)" : ""));
            } else if (d != null && d.fromAttempt() == k + 1) {
                cases.put(c.id(), DEFERRED + " (" + d.decision() + ") after adverse attempts a1..a" + k);
            } else {
                cases.put(c.id(), "NOT SUCCESSFUL: last attempt a" + k + " " + last + " (preserved; not execution credit)");
            }
        }
        if (published != null) {
            for (var e : published.entrySet()) {
                String name = e.getKey();
                if (name.equals("NOT-PUBLISHED.txt")) {
                    continue;
                }
                String[] p = name.split("/", 2);
                Case c = scope.get(p[0]);
                if (c == null || !c.sanitized()) {
                    problems.add("raw and sanitized separation: " + name + " is published but its case has no sanitized obligation");
                } else if (!exact.containsKey(name)) {
                    problems.add("published member " + name + " has no exact counterpart");
                }
                String t = decode(e.getValue());
                if (t == null || RAW_ID.matcher(t).find()) {
                    problems.add("published member " + name + " carries an unsanitized raw identifier");
                }
            }
        }
        return new Population(problems, cases, attempts);
    }

    private static String attempt(Schedule s, Case c, int n, Map<String, byte[]> files, Map<String, String> record, String recordSha, Guest g,
                                  Set<String> attached, Map<String, byte[]> published, List<String> problems) {
        String where = c.id() + "/a" + n;
        if (files.containsKey("DEFERRED")) {
            problems.add("unauthorized deferral: " + where + " carries a DEFERRED marker (a deferral exists only in the authenticated schedule)");
        }
        // D4-45 CP-02: every admission-shaped member must be the admission of a phase of this case.
        Set<String> phaseFiles = new TreeSet<>();
        c.phases().forEach(ph -> phaseFiles.add("ADMISSION-" + ph.name() + ".txt"));
        for (String name : files.keySet()) {
            if (name.toUpperCase(java.util.Locale.ROOT).startsWith("ADMISSION") && !phaseFiles.contains(name)) {
                problems.add("unexpected admission-shaped member " + where + "/" + name + " (not an admission of a phase of " + c.id() + ")");
            }
        }
        int admitted = 0;
        for (Phase ph : c.phases()) {
            byte[] b = files.get("ADMISSION-" + ph.name() + ".txt");
            if (b == null) {
                break;
            }
            admitted++;
            Map<String, String> a = parseAdmission(decode(b));
            if (a == null) {
                problems.add(where + " admission " + ph.name() + " is malformed");
                continue;
            }
            Map<String, String> want = new LinkedHashMap<>();
            want.put("SCHEDULE", s.id());
            want.put("SCHEDULE_SHA256", s.sha256());
            want.put("CASE", c.id());
            want.put("ATTEMPT", Integer.toString(n));
            want.put("PHASE", ph.name());
            want.put("OPERATION", ph.operation());
            want.put("RECORDER", c.recorder());
            want.put("GUEST", c.guest());
            want.put("GUEST_MACHINE", g.machine());
            want.put("AUTHORITY", record.get("record"));
            want.put("GENERATION", record.get("generation"));
            want.put("RECORD_SHA256", recordSha);
            want.put("BASELINE", s.header().get("execution_baseline"));
            // D4-45 CP-02 (D4-43-IR-02): the execution identity the guest guard admitted must be the record's.
            want.put("BUILD_SHA256", record.get("build_sha256"));
            want.put("SCRIPTS_SHA256", record.get("scripts_sha256"));
            want.put("JDK", record.get("jdk"));
            for (var w : want.entrySet()) {
                if (w.getValue() == null || !w.getValue().equals(a.get(w.getKey()))) {
                    problems.add(where + " admission " + ph.name() + ": " + w.getKey() + "=" + a.get(w.getKey()) + ", required " + w.getValue()
                            + (w.getKey().equals("GENERATION") || w.getKey().equals("RECORD_SHA256") ? " (mixed-generation provenance)" : ""));
                }
            }
            try {
                java.time.Instant.parse(a.get("AT"));
            } catch (java.time.format.DateTimeParseException e) {
                problems.add(where + " admission " + ph.name() + " has no valid admission time");
            }
            String resumes = a.get("RESUMES");
            if (!resumes.equals("none") && !(admitted == 1 && resumes.equals("a" + (n - 1)))) {
                problems.add(where + " incorrect resume identity " + resumes);
            }
            if (!attached.contains(a.get("MEDIUM_DESCRIPTOR_SHA256"))) {
                problems.add(where + " admission " + ph.name() + " names medium descriptor " + a.get("MEDIUM_DESCRIPTOR_SHA256")
                        + ", which the host did not attach to VM " + g.vmGuid() + " for generation " + record.get("generation") + " and this record");
            }
        }
        for (int i = admitted; i < c.phases().size(); i++) {
            if (files.containsKey("ADMISSION-" + c.phases().get(i).name() + ".txt")) {
                problems.add(where + " phase " + c.phases().get(i).name() + " is admitted without its earlier phase");
            }
        }
        if (admitted == 0) {
            problems.add(where + " has no recorder admission (recorder provenance missing)");
        }
        for (var f : files.entrySet()) {
            String name = f.getKey();
            if (name.equals("DEFERRED") || name.toUpperCase(java.util.Locale.ROOT).startsWith("ADMISSION") || name.startsWith("diag/")
                    || name.equals("STATUS")) {
                continue;
            }
            if (!c.members().contains(name)) {
                problems.add("unexpected evidence member " + where + "/" + name);
                continue;
            }
            if (text(name)) {
                String t = decode(f.getValue());
                Matcher m = TOKEN.matcher(t == null ? "" : t);
                while (m.find()) {
                    String want = switch (m.group(1)) {
                        case "SCHEDULE_SHA256" -> s.sha256();
                        case "CASE" -> c.id();
                        case "ATTEMPT" -> Integer.toString(n);
                        case "GENERATION" -> record.get("generation");
                        case "RECORD_SHA256" -> recordSha;
                        default -> record.get("record");
                    };
                    if (!m.group(2).equals(want)) {
                        problems.add(where + "/" + name + " records " + m.group(1) + "=" + m.group(2) + ", required " + want
                                + " (mixed-generation or foreign evidence)");
                    }
                }
            }
        }
        String status;
        byte[] st = files.get("STATUS");
        if (st == null) {
            status = "INTERRUPTED";
        } else {
            String t = decode(st);
            Matcher m = Pattern.compile("STATUS=([A-Z]+) CASE=(\\S+) ATTEMPT=(\\d+) AT=\\S+\n").matcher(t == null ? "" : t);
            if (!m.matches() || !STATUSES.contains(m.group(1)) || !m.group(2).equals(c.id()) || !m.group(3).equals(Integer.toString(n))) {
                problems.add(where + " STATUS is malformed, foreign or an unauthorized deferral: " + (t == null ? "binary" : t.strip()));
                return "INVALID-STATUS";
            }
            status = m.group(1);
        }
        if (status.equals("COMPLETE")) {
            if (admitted != c.phases().size()) {
                problems.add(where + " is COMPLETE without every phase admitted");
            }
            for (String m : c.members()) {
                if (!files.containsKey(m)) {
                    problems.add("missing required raw member " + where + "/" + m + " of a COMPLETE attempt");
                } else if (published != null && c.sanitized() && text(m) && !published.containsKey(c.id() + "/a" + n + "/" + m)) {
                    problems.add("missing required sanitized member " + where + "/" + m);
                }
            }
        }
        if (published != null && c.sanitized() && !status.equals("COMPLETE")) {
            for (String name : files.keySet()) {
                if (c.members().contains(name) && text(name) && !published.containsKey(c.id() + "/a" + n + "/" + name)) {
                    problems.add("missing required sanitized member " + where + "/" + name + " of an adverse attempt");
                }
            }
        }
        return status;
    }

    // ---- retention and deletion (D4-45 CP-05) --------------------------------------------------------------------------

    /** A retained member: relative path (with '/'), SHA-256 and byte length. */
    public record Member(String path, String sha256, long size) {
    }

    /** Cleanup mode: explicit, never inferred from the number of guests. */
    public static String scopeName(String mode, Map<String, String> guests) {
        return mode.equals("full") ? "full" : "scoped-" + String.join("+", guests.keySet()).replace("GAS-GateB-", "");
    }

    /** The receipt's file name at {@code <destination>\<schedule id>\}. */
    public static String receiptName(String mode, Map<String, String> guests) {
        return "RETENTION-RECEIPT-" + scopeName(mode, guests) + ".txt";
    }

    /**
     * The canonical receipt (built by the operator, approved only by the owner's digest): mode, guests with VM GUIDs,
     * authority, destination and its volume identity, EVERY retained member with digest and length, every attempt.
     */
    public static String receiptText(Schedule s, Map<String, String> record, String recordSha, String mode, Map<String, String> guests,
                                     String volume, List<Member> members, Map<String, String> attempts) {
        StringBuilder b = new StringBuilder("receipt=" + RECEIPT_SCHEMA + "\nschedule=" + s.id() + "\nschedule_sha256=" + s.sha256() + "\nrecord="
                + record.get("record") + "\ngeneration=" + record.get("generation") + "\nrecord_sha256=" + recordSha + "\nmode=" + mode + "\n");
        new TreeMap<>(guests).forEach((k, v) -> b.append("guest=").append(k).append('|').append(v).append('\n'));
        b.append("destination=").append(s.header().get("retention_destination")).append('|').append(volume).append('\n');
        members.stream().sorted(java.util.Comparator.comparing(Member::path))
                .forEach(m -> b.append("member=").append(m.path()).append('|').append(m.sha256()).append('|').append(m.size()).append('\n'));
        new TreeMap<>(attempts).forEach((k, v) -> b.append("attempt=").append(k).append('|').append(v).append('\n'));
        return b.toString();
    }

    /** A deletion target: {@code vm=<name>|<guid>}, {@code file=<rel>|<size>|<identity>} or {@code dir=<rel>}. */
    public record Plan(List<String> header, List<String> vms, List<String> files, List<String> dirs) {
    }

    /** The canonical, digest-identified plan text (vms in name order, files by path, directories deepest first). */
    public static String planText(Plan p) {
        StringBuilder b = new StringBuilder("plan=" + PLAN_SCHEMA + "\n");
        p.header().forEach(h -> b.append(h).append('\n'));
        p.vms().stream().sorted().forEach(v -> b.append("vm=").append(v).append('\n'));
        p.files().stream().sorted().forEach(f -> b.append("file=").append(f).append('\n'));
        p.dirs().stream().sorted(java.util.Comparator.comparingInt((String d) -> -d.split("/").length).thenComparing(java.util.Comparator.naturalOrder()))
                .forEach(d -> b.append("dir=").append(d).append('\n'));
        return b.toString();
    }

    /**
     * D4-45 CP-05 interruption: null when every started cleanup completed. Otherwise the refusal, naming the exact prior
     * plan and its recorded per-target outcomes; a ledger whose deletions are not targets of its own plan, or whose plan
     * bytes are absent or altered, is CONFLICTING. No automatic retry; reconciliation is an owner procedure (deferred).
     * {@code planBytes}: the preserved plan file for a digest, or null.
     */
    public static String cleanupLedgerProblem(List<String> ledger, java.util.function.Function<String, byte[]> planBytes) {
        String open = null;
        List<String> deleted = new ArrayList<>();
        List<String> conflicts = new ArrayList<>();
        for (String l : ledger) {
            Map<String, String> kv = tokens(l);
            String type = kv.getOrDefault("#type", "");
            switch (type) {
                case "CLEANUP-STARTED" -> {
                    if (open != null) {
                        conflicts.add("a second cleanup started while plan " + open + " was open");
                    }
                    open = kv.get("plan");
                    deleted.clear();
                    if (open == null || !SHA.matcher(open).matches()) {
                        conflicts.add("CLEANUP-STARTED without a plan digest: " + l);
                    }
                }
                case "DELETED", "REMOVED-WITH-VM", "REMOVED-VM", "REMOVED-DIR" -> {
                    if (open == null || !open.equals(kv.get("plan"))) {
                        conflicts.add(type + " outside its started plan: " + l);
                    } else {
                        deleted.add(kv.getOrDefault("line", "?"));
                    }
                }
                case "CLEANUP-COMPLETED" -> {
                    if (open == null || !open.equals(kv.get("plan"))) {
                        conflicts.add("CLEANUP-COMPLETED without its started plan: " + l);
                    }
                    open = null;
                }
                case "CLEANUP-REFUSED" -> {
                }
                default -> conflicts.add("unknown cleanup ledger entry: " + l);
            }
        }
        if (open != null) {
            byte[] pb = planBytes.apply(open);
            if (pb == null || !PersistentGuard.sha256(pb).equals(open)) {
                conflicts.add("the started plan " + open + " is not preserved byte-identically at the destination");
            } else {
                String text = decode(pb);
                List<String> pl = text == null ? List.of() : List.of(text.split("\n", -1));
                List<String> outcomes = new ArrayList<>();
                for (String t : deleted) {
                    int n = t.matches("[1-9][0-9]{0,5}") ? Integer.parseInt(t) : -1;
                    if (n < 1 || n > pl.size() || !(pl.get(n - 1).startsWith("vm=") || pl.get(n - 1).startsWith("file=") || pl.get(n - 1).startsWith("dir="))) {
                        conflicts.add("recorded deletion line " + t + " is not a target of plan " + open);
                    } else {
                        outcomes.add(pl.get(n - 1));
                    }
                }
                deleted.clear();
                deleted.addAll(outcomes);
            }
        }
        if (!conflicts.isEmpty()) {
            return "CONFLICTING cleanup ledger (refused; nothing inferred): " + String.join("; ", conflicts);
        }
        if (open != null) {
            return "an earlier cleanup (plan " + open + ") started and did not complete; recorded outcomes: " + (deleted.isEmpty() ? "none" : deleted)
                    + ". Absent targets are not inferred deleted; no automatic retry; owner reconciliation is DEFERRED";
        }
        return null;
    }
}
