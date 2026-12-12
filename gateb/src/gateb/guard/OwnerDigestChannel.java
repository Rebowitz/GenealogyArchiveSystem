package gateb.guard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-42 FC-05, corrected under D4-43 CP-04 (FP-IR-01, GAS-P4-012): the channels through which
 * {@link PersistentGuard} receives the owner-approved digest of the persistent-preparation record.
 * <p>
 * <b>Trust boundary (D4-43 §24; also gateb/vm/README.md "Authority trust boundary").</b> Neither channel is
 * independently owner-controlled merely because of where it is stored. The host channel is trusted only to the extent
 * that (a) only the owner's GitHub account can create or change the repository variable {@value PersistentGuard#HOST_VARIABLE}
 * of {@value #REPOSITORY} (repository administration rights; an owner verification prerequisite that this builder has
 * NOT inspected), (b) the authenticated GitHub CLI session on the host is the owner's account {@value #OWNER_LOGIN}
 * (checked at every use: the authenticated login must equal it), and (c) host administrators are trusted (they control
 * the owner's credential store, Hyper-V and the workspace; a hostile host administrator is outside the model). The guest
 * channel, a read-only optical authority medium, establishes NOTHING about its own provenance: the guest admits exactly
 * one medium whose contents agree with themselves and with the guest's own record, and the host establishes provenance
 * separately (the attachment ledger written by {@code 07-AuthorityMedium.ps1} after it verified the host channel, which
 * export cross-checks against the descriptor digest each guest admission records). A guest administrator controls the
 * guest kernel; a hostile guest kernel is outside the model.
 * <p>
 * <b>Host client admission (D4-43 §25).</b> The GitHub CLI is used only from its fixed installed path {@link #GH} (no
 * PATH resolution, no caller-selected executable; the {@code ProgramFiles} variable is not consulted). The executable and
 * every directory above it must be owned by SYSTEM, Administrators or TrustedInstaller and grant no modifying right to
 * anyone else (the drive root may let users add subdirectories). The caller's environment must not carry an endpoint,
 * credential, configuration, transport or debugging override ({@link #OVERRIDES}); the child receives a minimal
 * allow-listed environment; the gh configuration may not redirect the transport ({@code http_unix_socket}). The query
 * names the endpoint ({@code --hostname github.com}) and repository explicitly and must return exactly the requested
 * variable name with one digest. Each query is a fresh process with its own bounded output buffer: an observation
 * deadline is separate from process retirement (the process and its descendants are destroyed and awaited under their
 * own bound), and the output of a timed-out, truncated, incomplete or failed process is discarded, never admitted.
 * Residuals: the JDK's ACL view does not expose generic access bits; the image check compares the started process's
 * reported image with {@link #GH} when the OS reports it.
 */
public final class OwnerDigestChannel {

    public static final String HOST = "github-repository-variable";
    public static final String GUEST = "authority-medium";
    public static final String REPOSITORY = "Rebowitz/GenealogyArchiveSystem";
    /** The only admitted endpoint. */
    public static final String ENDPOINT = "github.com";
    /** The only admitted authenticated identity (the repository owner's account). */
    public static final String OWNER_LOGIN = "Rebowitz";
    /** The only admitted GitHub CLI executable (fixed; never resolved through PATH or ProgramFiles). */
    public static final Path GH = Path.of("C:\\Program Files\\GitHub CLI\\gh.exe");
    public static final String MEDIUM_LABEL = "GASPV";
    public static final String MEDIUM_DIR = "GASPV";
    public static final String MEDIUM_FILE = "GASPV/PV.sha256";
    public static final String MEDIUM_DESCRIPTOR = "GASPV/MEDIUM.txt";
    public static final String MEDIUM_RECORD = "GASPV/PERSISTENT-PREPARATION.authorization";
    /** The medium descriptor: exactly these keys, each once, in this order. */
    public static final List<String> DESCRIPTOR_KEYS = List.of("medium_format", "record", "generation", "stage", "guest", "guest_machine",
            "record_sha256", "valid_until");
    /** Caller-environment overrides of the CLI's endpoint, credentials, configuration, transport or diagnostics. */
    public static final List<String> OVERRIDES = List.of("GH_HOST", "GH_TOKEN", "GITHUB_TOKEN", "GH_ENTERPRISE_TOKEN", "GITHUB_ENTERPRISE_TOKEN",
            "GH_CONFIG_DIR", "XDG_CONFIG_HOME", "GH_REPO", "GH_PATH", "GH_DEBUG", "DEBUG", "GODEBUG", "HTTP_PROXY", "HTTPS_PROXY", "ALL_PROXY",
            "NO_PROXY", "SSL_CERT_FILE", "SSL_CERT_DIR");
    /** Variables passed to the child (others are dropped). */
    static final List<String> PASSED = List.of("SystemRoot", "SystemDrive", "windir", "APPDATA", "LOCALAPPDATA", "USERPROFILE", "HOMEDRIVE",
            "HOMEPATH", "USERNAME", "USERDOMAIN", "COMPUTERNAME", "TEMP", "TMP", "ProgramData", "OS", "PROCESSOR_ARCHITECTURE");
    static final Set<String> TRUSTED_OWNERS = Set.of("BUILTIN\\Administrators", "NT AUTHORITY\\SYSTEM", "NT SERVICE\\TrustedInstaller");
    static final Set<AclEntryPermission> MODIFY = EnumSet.of(AclEntryPermission.WRITE_DATA, AclEntryPermission.APPEND_DATA,
            AclEntryPermission.WRITE_NAMED_ATTRS, AclEntryPermission.WRITE_ATTRIBUTES, AclEntryPermission.DELETE, AclEntryPermission.DELETE_CHILD,
            AclEntryPermission.WRITE_ACL, AclEntryPermission.WRITE_OWNER);
    public static final Duration DEADLINE = Duration.ofSeconds(60);
    public static final Duration RETIRE = Duration.ofSeconds(15);
    public static final int OUTPUT_CAP = 4096;
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");

    /** An admitted authority medium: its descriptor, the record copy it carries, and the descriptor's digest. */
    public record Medium(Map<String, String> descriptor, byte[] record, String descriptorSha256, String root) {
    }

    /** A channel observation: the digest (and for the guest, the admitted medium), or null with the reason. */
    public record Reading(String channel, String digest, String detail, Medium medium) {
        public Reading(String channel, String digest, String detail) {
            this(channel, digest, detail, null);
        }
    }

    private OwnerDigestChannel() {
    }

    /** Validates a channel value: exactly one lower-case SHA-256 hex digest (surrounding whitespace ignored). */
    public static Reading parse(String channel, String raw) {
        String v = raw == null ? "" : raw.strip();
        return SHA.matcher(v).matches() ? new Reading(channel, v, "ok") : new Reading(channel, null, "value is not a SHA-256 digest");
    }

    // ---- host channel --------------------------------------------------------------------------------------------

    /** Caller-environment problems (names only; values are never reported). */
    public static List<String> environmentProblems(Map<String, String> env, String userHome) {
        List<String> problems = new ArrayList<>();
        for (String k : new TreeSet<>(env.keySet())) {
            if (OVERRIDES.contains(k.toUpperCase(Locale.ROOT))) {
                problems.add("the caller's environment sets " + k + " (endpoint, credential, configuration, transport or debug override)");
            }
        }
        String appdata = get(env, "APPDATA");
        // The host channel is Windows-only: the expected location is Windows path text on every build platform (a Path would
        // use the build platform's separator).
        String expected = userHome == null ? null : userHome.replaceAll("[\\\\/]+$", "") + "\\AppData\\Roaming";
        if (appdata == null || expected == null || !appdata.equalsIgnoreCase(expected)) {
            problems.add("APPDATA is not the account profile's AppData\\Roaming (the CLI configuration location would be caller-selected)");
        }
        return problems;
    }

    /** The minimal allow-listed child environment, with prompts, update checks and colour disabled. */
    public static Map<String, String> childEnvironment(Map<String, String> env) {
        Map<String, String> child = new LinkedHashMap<>();
        for (String k : PASSED) {
            String v = get(env, k);
            if (v != null) {
                child.put(k, v);
            }
        }
        String root = get(env, "SystemRoot");
        child.put("PATH", (root == null ? "C:\\Windows" : root) + "\\System32");
        child.put("GH_PROMPT_DISABLED", "1");
        child.put("GH_NO_UPDATE_NOTIFIER", "1");
        child.put("GH_SPINNER_DISABLED", "1");
        child.put("NO_COLOR", "1");
        return child;
    }

    private static String get(Map<String, String> env, String key) {
        for (var e : env.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    /** Problems of the CLI configuration text ({@code config.yml}); null text means the CLI's defaults. */
    public static List<String> configProblems(String configYml) {
        List<String> problems = new ArrayList<>();
        if (configYml == null) {
            return problems;
        }
        for (String line : configYml.split("\n")) {
            var m = Pattern.compile("^\\s*http_unix_socket:\\s*(.*?)\\s*$").matcher(line.replace("\r", ""));
            if (m.matches() && !m.group(1).isEmpty() && !m.group(1).equals("\"\"") && !m.group(1).equals("''")) {
                problems.add("the CLI configuration redirects the transport (http_unix_socket)");
            }
        }
        return problems;
    }

    /** One observed object of the executable's chain. {@code writers}: "principal:rights" of modifying allow entries. */
    public record ObjectObservation(String path, boolean regularFile, boolean link, String owner, List<String> writers) {
    }

    /** Executable-origin problems over the chain [executable, its directory, ..., drive root]. Pure. */
    public static List<String> originProblems(List<ObjectObservation> chain) {
        List<String> problems = new ArrayList<>();
        if (chain.isEmpty()) {
            problems.add("the GitHub CLI executable could not be observed");
            return problems;
        }
        for (int i = 0; i < chain.size(); i++) {
            ObjectObservation o = chain.get(i);
            if (o.link()) {
                problems.add(o.path() + " is a link or reparse point");
            }
            if (i == 0 && !o.regularFile()) {
                problems.add(o.path() + " is not a regular file");
            }
            if (o.owner() == null || !TRUSTED_OWNERS.contains(o.owner())) {
                problems.add(o.path() + ": owner " + o.owner() + " is not SYSTEM, Administrators or TrustedInstaller");
            }
            for (String w : o.writers()) {
                String principal = w.substring(0, w.lastIndexOf(':'));
                if (!TRUSTED_OWNERS.contains(principal)) {
                    problems.add(o.path() + ": " + w + " (untrusted modifying right)");
                }
            }
        }
        return problems;
    }

    /** Observes one object with the JDK's ACL view (no link following). The drive root may grant add-subdirectory. */
    static ObjectObservation observe(Path p, boolean root) {
        try {
            BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            AclFileAttributeView v = Files.getFileAttributeView(p, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            List<String> writers = new ArrayList<>();
            for (AclEntry e : v.getAcl()) {
                if (e.type() != AclEntryType.ALLOW || e.flags().contains(AclEntryFlag.INHERIT_ONLY)) {
                    continue;
                }
                Set<AclEntryPermission> m = EnumSet.noneOf(AclEntryPermission.class);
                m.addAll(e.permissions());
                m.retainAll(MODIFY);
                if (root) {
                    m.remove(AclEntryPermission.APPEND_DATA);
                }
                if (!m.isEmpty()) {
                    writers.add(e.principal().getName() + ":" + new TreeSet<>(m.stream().map(Enum::name).toList()));
                }
            }
            return new ObjectObservation(p.toString(), a.isRegularFile(), a.isSymbolicLink() || a.isOther(), v.getOwner().getName(), writers);
        } catch (IOException | RuntimeException e) {
            return new ObjectObservation(p.toString(), false, false, null, List.of("unobservable:" + e.getClass().getSimpleName()));
        }
    }

    /** Status of one bounded child-process observation. */
    public enum Status { EXITED, TIMED_OUT, TRUNCATED, INCOMPLETE, NOT_STARTED, WRONG_IMAGE }

    /**
     * One bounded observation. {@code output} is non-null only for {@link Status#EXITED}: a timed-out, truncated,
     * incomplete or substituted process yields no output at all. {@code retired}: the process (and its descendants) were
     * confirmed gone within the separate retirement bound.
     */
    public record Outcome(Status status, int exitCode, String output, boolean retired, String detail) {
    }

    /** Runs {@code cmd} with exactly {@code env}, a separate observation deadline and retirement bound, and an output cap. */
    public static Outcome runBounded(List<String> cmd, Map<String, String> env, Duration deadline, Duration retire, int cap, Path expectedImage) {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().clear();
        pb.environment().putAll(env);
        Process p;
        try {
            p = pb.start();
        } catch (IOException e) {
            return new Outcome(Status.NOT_STARTED, -1, null, true, "not runnable: " + e.getClass().getSimpleName());
        }
        if (expectedImage != null) {
            var image = p.info().command();
            if (image.isPresent() && !image.get().equalsIgnoreCase(expectedImage.toString())) {
                boolean gone = retire(p, retire);
                return new Outcome(Status.WRONG_IMAGE, -1, null, gone, "the started image " + image.get() + " is not " + expectedImage);
            }
        }
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        AtomicBoolean truncated = new AtomicBoolean();
        AtomicBoolean eof = new AtomicBoolean();
        Thread reader = new Thread(() -> {
            byte[] b = new byte[1024];
            try (InputStream in = p.getInputStream()) {
                int n;
                while ((n = in.read(b)) >= 0) {
                    synchronized (buf) {
                        if (buf.size() + n > cap) {
                            truncated.set(true);
                        } else {
                            buf.write(b, 0, n);
                        }
                    }
                }
                eof.set(true);
            } catch (IOException ignored) {
                // stream closed by retirement: output incomplete
            }
        }, "bounded-output");
        reader.setDaemon(true);
        reader.start();
        try {
            p.getOutputStream().close();
            if (!p.waitFor(deadline.toMillis(), TimeUnit.MILLISECONDS)) {
                boolean gone = retire(p, retire);
                return new Outcome(Status.TIMED_OUT, -1, null, gone, "no exit within " + deadline.toSeconds() + " s; output discarded; process "
                        + (gone ? "retired" : "NOT confirmed retired within " + retire.toSeconds() + " s"));
            }
            reader.join(retire.toMillis());
            if (!eof.get()) {
                boolean gone = retire(p, retire);
                return new Outcome(Status.INCOMPLETE, p.exitValue(), null, gone, "output not complete at exit (a descendant holds it); discarded");
            }
            if (truncated.get()) {
                return new Outcome(Status.TRUNCATED, p.exitValue(), null, true, "output exceeds " + cap + " bytes; discarded");
            }
            String out;
            synchronized (buf) {
                out = buf.toString(StandardCharsets.UTF_8);
            }
            return new Outcome(Status.EXITED, p.exitValue(), out, true, "exited " + p.exitValue());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            boolean gone = retire(p, retire);
            return new Outcome(Status.INCOMPLETE, -1, null, gone, "observation interrupted; output discarded");
        }
    }

    /** Destroys the process and its descendants and awaits them within {@code bound}; true when all are gone. */
    static boolean retire(Process p, Duration bound) {
        List<ProcessHandle> all = new ArrayList<>(p.descendants().toList());
        all.forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
        long end = System.nanoTime() + bound.toNanos();
        try {
            if (!p.waitFor(bound.toMillis(), TimeUnit.MILLISECONDS)) {
                return false;
            }
            for (ProcessHandle h : all) {
                long left = Math.max(1, (end - System.nanoTime()) / 1_000_000);
                try {
                    h.onExit().get(left, TimeUnit.MILLISECONDS);
                } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                    if (h.isAlive()) {
                        return false;
                    }
                }
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** The variable query's response: exactly one line "NAME TAB VALUE" naming the requested variable. Pure. */
    public static Reading classifyVariable(Outcome o) {
        return classifyVariable(o, PersistentGuard.HOST_VARIABLE);
    }

    /** D4-44 CP-02: as above for a named owner-set variable (the retention-receipt digest uses the same channel). */
    public static Reading classifyVariable(Outcome o, String variable) {
        if (o.status() != Status.EXITED) {
            return new Reading(HOST, null, "GitHub CLI " + o.status() + ": " + o.detail());
        }
        if (o.exitCode() != 0) {
            return new Reading(HOST, null, "GitHub CLI exited " + o.exitCode() + " (variable absent or not readable)");
        }
        String out = o.output().endsWith("\n") ? o.output().substring(0, o.output().length() - 1) : o.output();
        out = out.endsWith("\r") ? out.substring(0, out.length() - 1) : out;
        if (out.isEmpty() || out.contains("\n")) {
            return new Reading(HOST, null, "authority response is empty, multi-line or ambiguous");
        }
        String[] f = out.split("\t", -1);
        if (f.length != 2) {
            return new Reading(HOST, null, "authority response is malformed");
        }
        if (!f[0].equals(variable)) {
            return new Reading(HOST, null, "authority response names variable " + f[0] + " (wrong variable or repository)");
        }
        return parse(HOST, f[1]);
    }

    /** The authenticated identity: exactly {@link #OWNER_LOGIN}. Null when admitted, else the reason. Pure. */
    public static String loginProblem(Outcome o) {
        if (o.status() != Status.EXITED || o.exitCode() != 0) {
            return "the authenticated GitHub identity could not be established (" + o.status() + ", " + o.detail() + ")";
        }
        String login = o.output().strip();
        return login.equals(OWNER_LOGIN) ? null : "the GitHub CLI is authenticated as " + login + ", not the owner account " + OWNER_LOGIN;
    }

    /** The host channel: admission of the client, then the identity, then the variable (each a fresh bounded process). */
    public static Reading host() {
        return host(PersistentGuard.HOST_VARIABLE);
    }

    /** D4-44 CP-02: the owner-set repository variable {@code variable}, through the same admitted client and checks. */
    public static Reading host(String variable) {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
            return new Reading(HOST, null, "the host channel is read on the Windows host only");
        }
        String home = System.getProperty("user.home");
        List<String> problems = new ArrayList<>(environmentProblems(System.getenv(), home));
        Path config = Path.of(home, "AppData", "Roaming", "GitHub CLI", "config.yml");
        try {
            if (Files.exists(config, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(config, LinkOption.NOFOLLOW_LINKS) || Files.size(config) > 65536) {
                    problems.add("the CLI configuration file is not a bounded regular file");
                } else {
                    problems.addAll(configProblems(Files.readString(config, StandardCharsets.UTF_8)));
                }
            }
        } catch (IOException e) {
            problems.add("the CLI configuration is unreadable");
        }
        List<ObjectObservation> chain = new ArrayList<>();
        for (Path q = GH; q != null; q = q.getParent()) {
            chain.add(observe(q, q.getParent() == null));
        }
        problems.addAll(originProblems(chain));
        if (!problems.isEmpty()) {
            return new Reading(HOST, null, "host GitHub CLI not admitted: " + String.join("; ", problems));
        }
        Map<String, String> env = childEnvironment(System.getenv());
        String who = loginProblem(runBounded(List.of(GH.toString(), "api", "--hostname", ENDPOINT, "--method", "GET", "user", "--jq", ".login"),
                env, DEADLINE, RETIRE, OUTPUT_CAP, GH));
        if (who != null) {
            return new Reading(HOST, null, who);
        }
        return classifyVariable(runBounded(List.of(GH.toString(), "api", "--hostname", ENDPOINT, "--method", "GET",
                "repos/" + REPOSITORY + "/actions/variables/" + variable, "--jq", ".name + \"\\t\" + .value"),
                env, DEADLINE, RETIRE, OUTPUT_CAP, GH), variable);
    }

    // ---- guest channel -------------------------------------------------------------------------------------------

    /** A mounted read-only optical filesystem carrying {@value #MEDIUM_DIR}; {@code label} null when not observable. */
    public record Candidate(Path root, String label) {
    }

    /** The medium descriptor text for {@code guest} of an admitted record (one source of the format). */
    public static String descriptor(Map<String, String> record, String guest, String recordSha256) {
        String machine = "absent";
        for (String g : record.getOrDefault("guests", "").split(",")) {
            if (g.startsWith(guest + ":")) {
                machine = g.substring(g.lastIndexOf(':') + 1);
            }
        }
        return "medium_format=1\nrecord=" + record.get("record") + "\ngeneration=" + record.get("generation") + "\nstage=" + record.get("stage")
                + "\nguest=" + guest + "\nguest_machine=" + machine + "\nrecord_sha256=" + recordSha256 + "\nvalid_until=" + record.get("valid_until") + "\n";
    }

    /** Strict descriptor parsing: exactly {@link #DESCRIPTOR_KEYS}, once each, in order; null when malformed. */
    public static Map<String, String> parseDescriptor(String text) {
        Map<String, String> m = new LinkedHashMap<>();
        String[] lines = text.split("\n", -1);
        if (lines.length != DESCRIPTOR_KEYS.size() + 1 || !lines[DESCRIPTOR_KEYS.size()].isEmpty()) {
            return null;
        }
        for (int i = 0; i < DESCRIPTOR_KEYS.size(); i++) {
            String k = DESCRIPTOR_KEYS.get(i);
            if (!lines[i].startsWith(k + "=")) {
                return null;
            }
            m.put(k, lines[i].substring(k.length() + 1));
        }
        return m.get("medium_format").equals("1") ? m : null;
    }

    /** Admission of the guest's optical media (pure over the candidate roots; used by {@link #guest()} and the self-check). */
    public static Reading admitMedia(List<Candidate> candidates) {
        if (candidates.isEmpty()) {
            return new Reading(GUEST, null, "missing authority medium: no read-only optical medium carries " + MEDIUM_DIR);
        }
        if (candidates.size() > 1) {
            Set<String> digests = new TreeSet<>();
            for (Candidate c : candidates) {
                digests.add(String.valueOf(readBounded(c.root().resolve(MEDIUM_FILE), 128)));
            }
            return new Reading(GUEST, null, "multiple eligible authority media (" + candidates.size() + ")"
                    + (digests.size() > 1 ? " that disagree" : "") + "; exactly one is admitted");
        }
        Candidate c = candidates.get(0);
        if (c.label() != null && !c.label().equals(MEDIUM_LABEL)) {
            return new Reading(GUEST, null, "wrong medium: volume label " + c.label() + ", expected " + MEDIUM_LABEL);
        }
        String digestText = readBounded(c.root().resolve(MEDIUM_FILE), 128);
        String descText = readBounded(c.root().resolve(MEDIUM_DESCRIPTOR), 4096);
        byte[] record = readBytesBounded(c.root().resolve(MEDIUM_RECORD), 16384);
        if (digestText == null || descText == null || record == null) {
            return new Reading(GUEST, null, "wrong medium: " + MEDIUM_FILE + ", " + MEDIUM_DESCRIPTOR + " and " + MEDIUM_RECORD
                    + " must all be bounded regular files");
        }
        Reading d = parse(GUEST, digestText);
        if (d.digest() == null) {
            return d;
        }
        Map<String, String> desc = parseDescriptor(descText);
        if (desc == null) {
            return new Reading(GUEST, null, "wrong medium: malformed medium descriptor");
        }
        String recordSha = PersistentGuard.sha256(record);
        if (!recordSha.equals(d.digest()) || !recordSha.equals(desc.get("record_sha256"))) {
            return new Reading(GUEST, null, "the medium disagrees with itself (record copy, " + MEDIUM_FILE + " and descriptor digests differ)");
        }
        return new Reading(GUEST, d.digest(), "ok", new Medium(desc, record,
                PersistentGuard.sha256(descText.getBytes(StandardCharsets.US_ASCII)), c.root().toString()));
    }

    private static byte[] readBytesBounded(Path f, int cap) {
        try {
            if (!Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS) || Files.size(f) > cap) {
                return null;
            }
            return Files.readAllBytes(f);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String readBounded(Path f, int cap) {
        byte[] b = readBytesBounded(f, cap);
        return b == null ? null : new String(b, StandardCharsets.US_ASCII);
    }

    public static Reading guest() {
        try {
            List<Candidate> candidates = new ArrayList<>();
            if (System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
                for (Path root : java.nio.file.FileSystems.getDefault().getRootDirectories()) {
                    FileStore fs;
                    try {
                        fs = Files.getFileStore(root);
                    } catch (IOException notReady) {
                        continue;
                    }
                    String type = fs.type().toUpperCase(Locale.ROOT);
                    if ((type.equals("CDFS") || type.equals("UDF")) && fs.isReadOnly() && Files.exists(root.resolve(MEDIUM_DIR), LinkOption.NOFOLLOW_LINKS)) {
                        candidates.add(new Candidate(root, fs.name()));
                    }
                }
                return admitMedia(candidates);
            }
            for (String line : Files.readAllLines(Path.of("/proc/mounts"), StandardCharsets.UTF_8)) {
                List<String> f = List.of(line.split(" "));
                if (f.size() < 4 || !f.get(0).matches("/dev/sr[0-9]+") || !(f.get(2).equals("iso9660") || f.get(2).equals("udf"))
                        || !List.of(f.get(3).split(",")).contains("ro")) {
                    continue;
                }
                String mount = f.get(1).replace("\\040", " ");
                if (mount.contains("\\")) {
                    return new Reading(GUEST, null, "an optical mount point uses an escape this guard does not decode: " + f.get(1));
                }
                Path root = Path.of(mount);
                if (Files.exists(root.resolve(MEDIUM_DIR), LinkOption.NOFOLLOW_LINKS)) {
                    candidates.add(new Candidate(root, null));
                }
            }
            return admitMedia(candidates);
        } catch (IOException | RuntimeException e) {
            return new Reading(GUEST, null, "authority medium unreadable: " + e.getClass().getSimpleName());
        }
    }
}
