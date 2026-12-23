package gateb.harness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * TEST-ONLY hosted Prerequisite 8 (supplement Part A item 8 as limited by Part C.2; D4-46 Assignment 46, HI-03):
 * verification of the protected Windows application executable directories <b>through privileged use</b>, on the
 * actual objects that the formal run executes with privilege, not on a surrogate.
 * <p>
 * In hosted formal execution the only privileged use of application code is a WinSW service registration
 * ({@link Launcher}): the Service Control Manager runs the wrapper (as LocalSystem) and the wrapper starts the subject
 * from its class path (under an ADR-0010 virtual account or LocalSystem). Immediately before each such registration's
 * first privileged execution, {@link #admit} verifies natively ({@code Get-Acl} SDDL, read by this JVM):
 * <ul>
 *   <li>the actual wrapper directory, the wrapper executable and its configuration, and every class-path or JAR entry
 *       of the command the wrapper will run (with its directory);</li>
 *   <li>each such object and every ancestor up to the protected application root {@code %ProgramData%\GenealogyArchive}
 *       ({@link #root}): owner SYSTEM, Administrators or TrustedInstaller, and no allow entry (inheritable entries
 *       included) granting any other principal a write, append, delete, delete-child, attribute, permission or owner
 *       right; no link, junction or other reparse point;</li>
 *   <li>the shared ancestors above the root: trusted owner, and no other principal holding a right to replace or
 *       re-permission a child (delete, delete-child, permission or owner change, full control).</li>
 * </ul>
 * The rule is the production installer's application-trust rule (application code trusted to SYSTEM, Administrators and
 * TrustedInstaller only). As in the production installer, the Java runtime is an input of the command, not an
 * application directory, and is outside this rule (disclosed in the Assignment 46 record).
 * <p>
 * Each observation is reported to the item's bound event stream ({@link #sink}) as event {@value #EVENT}. A failed
 * verification throws {@link NotVerified} before the privileged execution; the dispatcher records the item's remaining
 * cases and every later stage NOT RUN (Part A: "a prerequisite that is not verified is recorded NOT RUN with its reason,
 * and the dependent execution does not start").
 */
public final class PrivilegedUse {

    public static final String EVENT = "Prerequisite 8 point of use";
    public static final String TRUSTED_INSTALLER_SID = "S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464";
    public static final Set<String> TRUSTED = Set.of("S-1-5-18", "S-1-5-32-544", TRUSTED_INSTALLER_SID);
    public static final String FIXTURE_LABEL = "PRIVILEGED-USE FIXTURE — NOT GATE B EVIDENCE";

    /** Write-type access bits: write/add-file, append/add-subdirectory, write EA, delete-child, write attributes, delete,
     *  write DAC, write owner, generic all, generic write, maximum allowed. */
    static final long WRITE_MASK = 0x2L | 0x4L | 0x10L | 0x40L | 0x100L | 0x10000L | 0x40000L | 0x80000L | 0x10000000L | 0x40000000L
            | 0x02000000L;
    /** Rights that let a principal replace or re-permission a child of a shared ancestor. */
    static final long REPLACE_MASK = 0x40L | 0x10000L | 0x40000L | 0x80000L | 0x10000000L | 0x02000000L;

    /** Required in formal Windows execution (set by the dispatcher); a fixture or shakedown never sets it. */
    public static volatile boolean required;
    /** Receives each observation (the dispatcher binds it to the current item's event stream). */
    public static volatile Consumer<Map<String, Object>> sink;

    /** A refused point of privileged use: nothing is executed with privilege; dependents are recorded NOT RUN. */
    public static final class NotVerified extends Error {
        private static final long serialVersionUID = 1L;

        public NotVerified(String message) {
            super(message);
        }
    }

    /** The result of one verification. */
    public record Observation(String use, Map<String, String> descriptors, List<String> defects) {
        public boolean verified() {
            return defects.isEmpty();
        }

        public Map<String, Object> event() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("use", use);
            m.put("verified", verified());
            m.put("objects", new LinkedHashMap<>(descriptors));
            m.put("defects", List.copyOf(defects));
            return m;
        }
    }

    private PrivilegedUse() {
    }

    /** The protected application root under which every hosted application executable directory is created. */
    public static Path root() {
        return Path.of(System.getenv("ProgramData"), "GenealogyArchive").toAbsolutePath().normalize();
    }

    /**
     * Point of privileged use: verifies {@code objects} and reports the observation; throws {@link NotVerified} on a
     * defect. No effect when not {@link #required}.
     */
    public static void admit(String use, List<Path> objects) {
        if (!required) {
            return;
        }
        Observation o;
        try {
            o = check(use, objects);
        } catch (IOException e) {
            o = new Observation(use, Map.of(), List.of("native descriptor observation failed: " + e.getMessage()));
        }
        Consumer<Map<String, Object>> s = sink;
        if (s != null) {
            s.accept(o.event());
        }
        if (!o.verified()) {
            throw new NotVerified("Prerequisite 8 (protected Windows application executable directories through privileged use) "
                    + "not verified at " + use + ": " + o.defects());
        }
    }

    /** The objects of one command: every {@code -cp} entry (a file with its directory) and the {@code -jar} file. */
    public static List<Path> commandObjects(List<String> cmd) {
        // JVM options end at the main class or at the -jar target; later tokens are application arguments.
        List<Path> out = new ArrayList<>();
        for (int i = 1; i < cmd.size(); i++) {
            String a = cmd.get(i);
            boolean cp = a.equals("-cp") || a.equals("-classpath") || a.equals("--class-path");
            if ((cp || a.equals("-jar")) && i + 1 < cmd.size()) {
                if (cp) {
                    for (String e : cmd.get(i + 1).split(java.io.File.pathSeparator)) {
                        if (!e.isBlank()) {
                            out.add(Path.of(e));
                        }
                    }
                    i++;
                    continue;
                }
                out.add(Path.of(cmd.get(i + 1)));
                break;
            }
            if (!a.startsWith("-")) {
                break;
            }
        }
        return out;
    }

    /** Verifies {@code objects} (with their directories and ancestors) natively. */
    public static Observation check(String use, List<Path> objects) throws IOException {
        Path root = root();
        List<String> defects = new ArrayList<>();
        Set<Path> strict = new LinkedHashSet<>();
        for (Path o : objects) {
            Path p = o.toAbsolutePath().normalize();
            if (!p.startsWith(root)) {
                defects.add(p + " lies outside the protected application root " + root);
                continue;
            }
            if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                strict.add(p);
                p = p.getParent();
            }
            for (Path a = p; a != null && a.startsWith(root); a = a.getParent()) {
                strict.add(a);
            }
        }
        Set<Path> shared = new LinkedHashSet<>();
        for (Path a = root.getParent(); a != null; a = a.getParent()) {
            shared.add(a);
        }
        List<Path> all = new ArrayList<>(strict);
        all.addAll(shared);
        for (Path p : all) {
            try {
                BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (a.isSymbolicLink() || a.isOther()) {
                    defects.add(p + " is a link, junction or other reparse point");
                }
            } catch (IOException e) {
                defects.add(p + " cannot be observed (" + e.getClass().getSimpleName() + ")");
            }
        }
        Map<String, String> sddl = sddl(all);
        Map<String, String> descriptors = new LinkedHashMap<>();
        for (Path p : all) {
            String s = sddl.get(p.toString());
            descriptors.put(p.toString(), s == null ? "(unobserved)" : s);
            defects.addAll(sddlDefects(p.toString(), s, !shared.contains(p)));
        }
        return new Observation(use, descriptors, defects);
    }

    /**
     * Pre-stage: the protected application root itself, created in the installer's shape by privileged use when absent
     * (owner Administrators, protected DACL, the two service SIDs read this directory only), then verified natively with
     * its shared ancestors.
     */
    public static Observation prepareRoot() throws IOException {
        Path root = root();
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectory(root);
            HostSetup.descriptor(root, "RX", "RX", false);
        }
        return check("pre-stage: protected application root " + root, List.of(root));
    }

    /** One {@code Get-Acl} invocation for all paths; path -> SDDL (absent when it could not be read). */
    static Map<String, String> sddl(List<Path> paths) throws IOException {
        Path list = Files.createTempFile("gateb-pu", ".txt");
        try {
            StringBuilder b = new StringBuilder();
            for (Path p : paths) {
                b.append(p).append('\n');
            }
            Files.writeString(list, b.toString(), StandardCharsets.UTF_8);
            String script = "$ErrorActionPreference='Stop'; foreach ($p in [IO.File]::ReadAllLines($env:GATEB_PU_LIST, "
                    + "[Text.Encoding]::UTF8)) { try { [Console]::Out.WriteLine('OK ' + (Get-Acl -LiteralPath $p).Sddl) } "
                    + "catch { [Console]::Out.WriteLine('ERR ' + $_.Exception.GetType().Name) } }";
            ProcessBuilder pb = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0",
                    "powershell.exe").toString(), "-NoProfile", "-NonInteractive", "-Command", script).redirectErrorStream(true);
            pb.environment().put("GATEB_PU_LIST", list.toString());
            Process proc = pb.start();
            proc.getOutputStream().close();
            byte[] out = proc.getInputStream().readAllBytes();
            try {
                if (!proc.waitFor(120, TimeUnit.SECONDS)) {
                    proc.destroyForcibly();
                    throw new IOException("Get-Acl timed out");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted");
            }
            List<String> lines = new String(out, StandardCharsets.UTF_8).lines().filter(l -> l.startsWith("OK ") || l.startsWith("ERR "))
                    .toList();
            if (proc.exitValue() != 0 || lines.size() != paths.size()) {
                throw new IOException("Get-Acl returned " + lines.size() + " results for " + paths.size() + " paths (exit "
                        + proc.exitValue() + ")");
            }
            Map<String, String> m = new LinkedHashMap<>();
            for (int i = 0; i < paths.size(); i++) {
                if (lines.get(i).startsWith("OK ")) {
                    m.put(paths.get(i).toString(), lines.get(i).substring(3).strip());
                }
            }
            return m;
        } finally {
            Files.deleteIfExists(list);
        }
    }

    // ---- pure SDDL rule (self-checked on every OS) --------------------------------------------------------------------

    private static final Map<String, String> ALIAS = Map.ofEntries(Map.entry("SY", "S-1-5-18"), Map.entry("BA", "S-1-5-32-544"),
            Map.entry("BU", "S-1-5-32-545"), Map.entry("AU", "S-1-5-11"), Map.entry("WD", "S-1-1-0"), Map.entry("CO", "S-1-3-0"),
            Map.entry("OW", "S-1-3-4"), Map.entry("SU", "S-1-5-6"), Map.entry("NS", "S-1-5-20"), Map.entry("LS", "S-1-5-19"),
            Map.entry("IU", "S-1-5-4"), Map.entry("AN", "S-1-5-7"), Map.entry("PU", "S-1-5-32-547"), Map.entry("BG", "S-1-5-32-546"));

    private static final Map<String, Long> RIGHTS = Map.ofEntries(Map.entry("GA", 0x10000000L), Map.entry("GR", 0x80000000L),
            Map.entry("GW", 0x40000000L), Map.entry("GX", 0x20000000L), Map.entry("RC", 0x20000L), Map.entry("SD", 0x10000L),
            Map.entry("WD", 0x40000L), Map.entry("WO", 0x80000L), Map.entry("CC", 0x1L), Map.entry("DC", 0x2L), Map.entry("LC", 0x4L),
            Map.entry("SW", 0x8L), Map.entry("RP", 0x10L), Map.entry("WP", 0x20L), Map.entry("DT", 0x40L), Map.entry("LO", 0x80L),
            Map.entry("CR", 0x100L), Map.entry("FA", 0x1F01FFL), Map.entry("FR", 0x120089L), Map.entry("FW", 0x120116L),
            Map.entry("FX", 0x1200A0L));

    static String sid(String s) {
        return ALIAS.getOrDefault(s.toUpperCase(Locale.ROOT), s.toUpperCase(Locale.ROOT).startsWith("S-") ? s.toUpperCase(Locale.ROOT) : s);
    }

    /** Access mask of an SDDL rights field, or -1 when it cannot be interpreted. */
    static long mask(String rights) {
        if (rights.startsWith("0x") || rights.startsWith("0X")) {
            try {
                return Long.parseLong(rights.substring(2), 16);
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        if (rights.length() % 2 != 0) {
            return -1;
        }
        long m = 0;
        for (int i = 0; i < rights.length(); i += 2) {
            Long r = RIGHTS.get(rights.substring(i, i + 2).toUpperCase(Locale.ROOT));
            if (r == null) {
                return -1;
            }
            m |= r;
        }
        return m;
    }

    /**
     * Defects of one object's descriptor. {@code strict}: an application object or an ancestor up to the root (no write
     * right of any kind for an untrusted principal, inheritable entries included); otherwise a shared ancestor (no
     * replace or re-permission right; inherit-only entries do not apply to the ancestor itself).
     */
    public static List<String> sddlDefects(String path, String sddl, boolean strict) {
        List<String> d = new ArrayList<>();
        if (sddl == null || sddl.isBlank()) {
            d.add(path + ": descriptor not observed");
            return d;
        }
        int o = sddl.indexOf("O:");
        int g = sddl.indexOf("G:");
        int dacl = sddl.indexOf("D:");
        if (o != 0 || dacl < 0) {
            d.add(path + ": descriptor has no owner or no DACL (" + sddl + ")");
            return d;
        }
        String owner = sid(sddl.substring(2, g > 0 && g < dacl ? g : dacl));
        if (!TRUSTED.contains(owner)) {
            d.add(path + ": owner " + owner + " is not SYSTEM, Administrators or TrustedInstaller");
        }
        int sacl = sddl.indexOf("S:", dacl);
        String body = sddl.substring(dacl + 2, sacl > dacl ? sacl : sddl.length());
        int first = body.indexOf('(');
        if (first < 0 || body.contains("NO_ACCESS_CONTROL")) {
            d.add(path + ": null or empty DACL (" + body + ")");
            return d;
        }
        for (String ace : body.substring(first).split("\\)")) {
            if (ace.isBlank()) {
                continue;
            }
            String[] f = ace.replace("(", "").split(";", -1);
            if (f.length < 6) {
                d.add(path + ": uninterpretable entry (" + ace + ")");
                continue;
            }
            String type = f[0].toUpperCase(Locale.ROOT);
            if (type.equals("D") || type.equals("OD")) {
                continue; // a deny entry grants nothing
            }
            if (!type.equals("A")) {
                d.add(path + ": unsupported entry type " + type + " (" + ace + ")");
                continue;
            }
            boolean inheritOnly = f[1].toUpperCase(Locale.ROOT).contains("IO");
            String who = sid(f[5]);
            if (TRUSTED.contains(who) || (!strict && inheritOnly)) {
                continue;
            }
            long m = mask(f[2]);
            if (m < 0) {
                d.add(path + ": uninterpretable rights " + f[2] + " for " + who);
            } else if ((m & (strict ? WRITE_MASK : REPLACE_MASK)) != 0) {
                d.add(path + ": " + who + " holds " + (strict ? "a write" : "a replace or re-permission") + " right (" + f[2]
                        + (inheritOnly ? ", inheritable" : "") + ")");
            }
        }
        return d;
    }

    // ---- labelled hosted fixture (Prepare, windows-2025; never evidence) ----------------------------------------------

    /**
     * {@code PrivilegedUse --fixture <subject classes>}: on a hosted Windows runner, lays out a service home, a stand-in
     * wrapper and its configuration and a subject class copy exactly as {@link Launcher} and {@link HostSetup} do (no
     * service is registered, nothing is executed with privilege), and shows that the point-of-use check admits that
     * layout and refuses a service-writable class directory and an object outside the root. Exit 0 only if all three hold.
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !args[0].equals("--fixture") || !ProcessOracle.windows()) {
            System.err.println("usage (Windows only): PrivilegedUse --fixture <subject classes>");
            System.exit(2);
        }
        System.out.println(FIXTURE_LABEL);
        HostSetup host = new HostSetup();
        boolean ok;
        try {
            Path classes = host.subjectClasses(Path.of(args[1]));
            Path work = host.workDirectory();
            Path home = new Launcher(work, classes, null).serviceHome();
            Path dir = Files.createDirectory(home.resolve("GenealogyArchiveWorker-1"));
            Path exe = Files.copy(Path.of(System.getProperty("java.home"), "bin", "java.exe"), dir.resolve("GenealogyArchiveWorker.exe"));
            Path xml = Files.writeString(dir.resolve("GenealogyArchiveWorker.xml"), "<service/>\n");
            HostSetup.ownTree(dir); // as Launcher.admitPrivilegedUse does before the check
            Observation pos = check("fixture registration", List.of(dir, exe, xml, classes));
            System.out.println("FIXTURE positive (actual harness layout): verified=" + pos.verified() + " " + pos.defects());
            Path writable = host.windowsDirectory("subjects", "M", "M");
            Observation neg = check("fixture service-writable classes", List.of(dir, exe, xml, writable));
            System.out.println("FIXTURE negative (service-writable class directory): verified=" + neg.verified() + " " + neg.defects());
            Path outside = Files.createTempFile("gateb-pu-outside", ".jar");
            Observation out = check("fixture outside the root", List.of(dir, exe, xml, outside));
            System.out.println("FIXTURE negative (object outside the root): verified=" + out.verified() + " " + out.defects());
            Files.deleteIfExists(outside);
            ok = pos.verified() && !neg.verified() && !out.verified();
        } finally {
            host.cleanup();
        }
        System.out.println("PRIVILEGED-USE FIXTURE " + (ok ? "OK" : "FAILED"));
        System.exit(ok ? 0 : 1);
    }
}
