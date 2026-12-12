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
 * A recorder never records a deferral. A successor schedule names {@code supersedes=<id>:<sha256>}; the superseded
 * schedule's bytes are kept in the checkout and every one of its cases and deferrals is carried forward unchanged.
 * <p>
 * <b>Retention.</b> The schedule names the approved {@code retention_destination} (outside the workspace) and the
 * receipt model: {@code owner-channel} (a receipt whose SHA-256 the owner sets in {@value #RETENTION_VARIABLE} after
 * verifying the retained bytes) or {@code git:<owner>/<repository>} (the same, and the receipt is also present
 * byte-identically in a named commit of that repository). A receipt the builder writes is not independent: without the
 * owner's digest it is refused whatever digests it contains.
 */
public final class EvidenceSchedule {

    public static final String FILE = "gateb/PERSISTENT-SCHEDULE.authorization";
    /** Superseded schedules are kept here as {@code <sha256>.schedule}. */
    public static final String HISTORY = "gateb/schedule-history";
    public static final String SCHEMA = "gateb-evidence-schedule/1";
    public static final String RECEIPT_SCHEMA = "gateb-retention-receipt/1";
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
     * schedule and phase operations are within the record's scope. {@code superseded}: the bytes of the schedule named by
     * {@code supersedes} (null when absent).
     */
    public static String bindingProblem(byte[] bytes, Map<String, String> record, byte[] superseded) {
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
        return supersessionProblem(s, superseded);
    }

    /** An amendment carries every superseded case and deferral forward unchanged; the superseded bytes must be kept. */
    static String supersessionProblem(Schedule s, byte[] superseded) {
        String sup = s.header().get("supersedes");
        if (sup.equals("none")) {
            return null;
        }
        if (superseded == null) {
            return "unauthorized schedule amendment: the superseded schedule " + sup + " is not preserved in " + HISTORY;
        }
        Object p = parse(superseded);
        if (p instanceof String why) {
            return "the superseded schedule is invalid: " + why;
        }
        Schedule old = (Schedule) p;
        if (!sup.equals(old.id() + ":" + old.sha256())) {
            return "unauthorized schedule amendment: the preserved schedule is not " + sup;
        }
        if (Integer.parseInt(old.generation()) >= Integer.parseInt(s.generation())) {
            return "unauthorized schedule amendment: a successor needs a higher authority generation";
        }
        for (Case c : old.cases().values()) {
            Case n = s.cases().get(c.id());
            if (n == null || !n.schedule().equals(c.schedule()) || !n.guest().equals(c.guest()) || !n.recorder().equals(c.recorder())
                    || !n.phases().equals(c.phases()) || !n.members().equals(c.members()) || n.sanitized() != c.sanitized()
                    || n.maxAttempts() < c.maxAttempts()) {
                return "unauthorized schedule amendment: superseded case " + c.id() + " is dropped or weakened";
            }
        }
        for (Deferral d : old.deferrals().values()) {
            if (!d.equals(s.deferrals().get(d.caseId()))) {
                return "unauthorized schedule amendment: superseded deferral of " + d.caseId() + " changed";
            }
        }
        for (Guest g : old.guests().values()) {
            if (!g.equals(s.guests().get(g.name()))) {
                return "unauthorized schedule amendment: superseded guest identity " + g.name() + " changed";
            }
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

    /**
     * Host ledger lines (Authority\attachments.txt) -> descriptor digests of media ATTACHED to {@code vmGuid} for exactly
     * this generation and record digest (a historical attachment of another generation or record is not applicable).
     */
    public static Set<String> applicableAttachments(List<String> ledger, String vmGuid, String generation, String recordSha) {
        Set<String> out = new TreeSet<>();
        for (String l : ledger) {
            String[] t = l.split(" ");
            if (t.length < 2 || !t[1].equals("ATTACHED")) {
                continue;
            }
            Map<String, String> kv = new LinkedHashMap<>();
            for (String x : t) {
                int eq = x.indexOf('=');
                if (eq > 0) {
                    kv.putIfAbsent(x.substring(0, eq), x.substring(eq + 1));
                }
            }
            if (vmGuid.equals(kv.get("vm")) && generation.equals(kv.get("generation")) && recordSha.equals(kv.get("record_sha256"))
                    && kv.get("descriptor_sha256") != null && SHA.matcher(kv.get("descriptor_sha256")).matches()) {
                out.add(kv.get("descriptor_sha256"));
            }
        }
        return out;
    }

    static boolean text(String path) {
        int dot = path.lastIndexOf('.');
        return dot > 0 && TEXT.contains(path.substring(dot).toLowerCase(java.util.Locale.ROOT));
    }

    private static final Pattern TOKEN = Pattern.compile("\\b(SCHEDULE_SHA256|CASE|ATTEMPT|GENERATION|RECORD_SHA256|AUTHORITY)=(\\S+)");
    private static final Pattern RAW_ID = Pattern.compile("VALID (?!sha256:)\\S+");

    /**
     * D4-44 CP-02 export completeness for one guest. {@code exact}: every file of the exported run directory (relative
     * path with '/', its bytes); {@code published}: the sanitized copy (null when verifying only the raw population,
     * e.g. before publication). The population is the schedule's: every case scheduled for {@code guest}. Pure.
     */
    public static Population population(Schedule s, Map<String, String> record, String recordSha, String guest, Set<String> attached,
                                        Map<String, byte[]> exact, Map<String, byte[]> published) {
        List<String> problems = new ArrayList<>();
        Map<String, String> cases = new TreeMap<>();
        Map<String, String> attempts = new TreeMap<>();
        Map<String, Case> scope = new TreeMap<>();
        s.cases().values().stream().filter(c -> c.guest().equals(guest)).forEach(c -> scope.put(c.id(), c));
        if (scope.isEmpty()) {
            problems.add("empty evidence population: schedule " + s.id() + " names no case for " + guest);
            return new Population(problems, cases, attempts);
        }
        Guest g = s.guests().get(guest);
        // case -> attempt -> files
        Map<String, Map<Integer, Map<String, byte[]>>> tree = new TreeMap<>();
        for (var e : exact.entrySet()) {
            String[] p = e.getKey().split("/", 3);
            if (p.length < 3 || !scope.containsKey(p[0]) || !ATTEMPT_DIR.matcher(p[1]).matches()) {
                problems.add("unexpected evidence path " + e.getKey() + " (not <scheduled case of " + guest + ">/a<N>/...)");
                continue;
            }
            String rest = p[2];
            if (!rest.startsWith("diag/") && (rest.contains("/") || !(MEMBER.matcher(rest).matches() || rest.equals("STATUS")
                    || rest.matches("ADMISSION-[a-z][a-z0-9-]{0,30}\\.txt")))) {
                problems.add("unsafe or unexpected member name " + e.getKey());
                continue;
            }
            tree.computeIfAbsent(p[0], k -> new TreeMap<>()).computeIfAbsent(Integer.parseInt(p[1].substring(1)), k -> new TreeMap<>())
                    .put(rest, e.getValue());
        }
        for (Case c : scope.values()) {
            Map<Integer, Map<String, byte[]>> at = tree.getOrDefault(c.id(), Map.of());
            Deferral d = s.deferrals().get(c.id());
            int k = at.isEmpty() ? 0 : java.util.Collections.max(at.keySet());
            for (int n = 1; n <= k; n++) {
                if (!at.containsKey(n)) {
                    problems.add("missing required attempt: " + c.id() + "/a" + n + " is absent while a" + k + " exists (an adverse attempt is never omitted)");
                }
            }
            if (k > c.maxAttempts()) {
                problems.add(c.id() + " has " + k + " attempts; the schedule permits " + c.maxAttempts());
            }
            if (d != null && k >= d.fromAttempt()) {
                problems.add(c.id() + "/a" + k + " was recorded although the case is deferred from attempt " + d.fromAttempt());
            }
            String last = null;
            for (var ae : at.entrySet()) {
                int n = ae.getKey();
                String st = attempt(s, c, n, ae.getValue(), record, recordSha, g, attached, published, problems);
                attempts.put(c.id() + "/a" + n, st);
                if (n < k && st.equals("COMPLETE")) {
                    problems.add("duplicate recording: " + c.id() + "/a" + n + " is COMPLETE and a further attempt a" + (n + 1) + " exists");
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
            for (var w : want.entrySet()) {
                if (!w.getValue().equals(a.get(w.getKey()))) {
                    problems.add(where + " admission " + ph.name() + ": " + w.getKey() + "=" + a.get(w.getKey()) + ", required " + w.getValue()
                            + (w.getKey().equals("GENERATION") || w.getKey().equals("RECORD_SHA256") ? " (mixed-generation provenance)" : ""));
                }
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
            if (name.equals("DEFERRED") || name.startsWith("ADMISSION-") || name.startsWith("diag/") || name.equals("STATUS")) {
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

    // ---- retention --------------------------------------------------------------------------------------------------

    /** The canonical receipt over verified exports (built by the operator; it is approved only through the owner's digest). */
    public static String receiptText(Schedule s, String scope, Map<String, String> exportManifests, Map<String, String> attempts) {
        StringBuilder b = new StringBuilder("receipt=" + RECEIPT_SCHEMA + "\nschedule=" + s.id() + "\nschedule_sha256=" + s.sha256()
                + "\ndestination=" + s.header().get("retention_destination") + "\nscope=" + scope + "\n");
        new TreeMap<>(exportManifests).forEach((k, v) -> b.append("export=").append(k).append('|').append(v).append('\n'));
        new TreeMap<>(attempts).forEach((k, v) -> b.append("attempt=").append(k).append('|').append(v).append('\n'));
        return b.toString();
    }

    /** The receipt's file name at the destination ({@code git}: its path in the retention repository). */
    public static String receiptName(Schedule s, String scope, boolean git) {
        return git ? GIT_RECEIPT_DIR + "/" + s.id() + "-" + scope + ".receipt" : "RETENTION-RECEIPT-" + scope + ".txt";
    }

    /** A Git observation of a retention commit: null fields when not observable. */
    public record GitObservation(String objectType, String repositoryUrl, byte[] receiptAtCommit) {
    }

    /**
     * D4-44 CP-02 cleanup eligibility against the retention contract (empty when eligible). {@code receipt}: the receipt
     * bytes at the approved destination; {@code approvedDigest}: the owner's digest from {@value #RETENTION_VARIABLE}
     * (null when unavailable); {@code exportManifests}: export label -> SHA-256 of its verified local manifest (only
     * exports whose local and retained manifests both re-verified byte-exactly); {@code retainedManifests}: the same for
     * the copies at the destination; {@code attempts}: the attempt classifications re-derived from the local exports;
     * {@code labels}: the export label required for each guest in the cleanup scope; {@code commit}/{@code git}: the
     * git-backed receipt (receipt model git:...).
     */
    public static List<String> retentionProblems(Schedule s, String scope, byte[] receipt, String approvedDigest, Map<String, String> labels,
                                                 Map<String, String> exportManifests, Map<String, String> retainedManifests,
                                                 Map<String, String> attempts, List<String> unresolved, String commit, GitObservation git) {
        List<String> problems = new ArrayList<>(unresolved);
        if (receipt == null) {
            problems.add("no retention receipt at the approved destination " + s.header().get("retention_destination"));
            return problems;
        }
        if (approvedDigest == null || !approvedDigest.equals(PersistentGuard.sha256(receipt))) {
            problems.add("unverified or fabricated retention receipt: its SHA-256 " + PersistentGuard.sha256(receipt)
                    + " is not the owner-approved digest (" + approvedDigest + ")");
        }
        Map<String, String> want = new TreeMap<>();
        labels.values().forEach(l -> {
            if (exportManifests.containsKey(l)) {
                want.put(l, exportManifests.get(l));
            }
        });
        for (var e : labels.entrySet()) {
            String l = e.getValue();
            if (!exportManifests.containsKey(l)) {
                problems.add("omitted required export " + l + " of " + e.getKey() + " (absent, incomplete or not re-verified locally)");
            } else if (!exportManifests.get(l).equals(retainedManifests.get(l))) {
                problems.add("incorrect retained bytes: the retained copy of " + l + " at the approved destination does not re-verify to manifest "
                        + exportManifests.get(l));
            }
        }
        String expected = receiptText(s, scope, want, attempts);
        String got = decode(receipt);
        if (got == null || !got.equals(expected)) {
            problems.add("the retention receipt does not cover exactly the required exports and attempts (including adverse and deferred ones) "
                    + "of the cleanup scope");
        }
        String model = s.header().get("retention_receipt");
        if (model.startsWith("git:")) {
            String repo = model.substring(4);
            if (commit == null || !COMMIT.matcher(commit).matches()) {
                problems.add("the git-backed retention model needs the 40-hex retention commit");
            } else if (git == null || !"commit".equals(git.objectType())) {
                problems.add("retention commit " + commit + " does not exist as a commit object in the retention repository");
            } else {
                String url = git.repositoryUrl() == null ? "" : git.repositoryUrl().replaceAll("\\.git$", "");
                if (!(url.endsWith("github.com/" + repo) || url.endsWith("github.com:" + repo))) {
                    problems.add("the retention repository " + git.repositoryUrl() + " is not " + repo);
                }
                if (git.receiptAtCommit() == null || !java.util.Arrays.equals(git.receiptAtCommit(), receipt)) {
                    problems.add("retention commit " + commit + " does not contain the receipt " + receiptName(s, scope, true));
                }
            }
        }
        return problems;
    }

    /**
     * An earlier cleanup that started and never completed is ambiguous: refused until a successor schedule names the
     * ledger's digest as reconciled. Null when no destructive action is pending reconciliation.
     */
    public static String ledgerProblem(Schedule s, List<String> ledger, String ledgerSha) {
        int open = 0;
        for (String l : ledger) {
            String[] t = l.split(" ");
            if (t.length > 1 && t[1].equals("CLEANUP-STARTED")) {
                open++;
            } else if (t.length > 1 && t[1].equals("CLEANUP-COMPLETED")) {
                open = Math.max(0, open - 1);
            }
        }
        if (open == 0 || ledgerSha.equals(s.header().get("reconciled_cleanup_ledger"))) {
            return null;
        }
        return "an earlier cleanup started and did not complete (ambiguous result); no destructive action until the owner reconciles the "
                + "actual state and a successor schedule names reconciled_cleanup_ledger=" + ledgerSha;
    }
}
