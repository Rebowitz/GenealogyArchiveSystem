package org.genealogyarchive.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * D4-41 CP-04 (GAS-P4-008; FEASIBILITY BRANCH, pending independent verification): the Windows trusted-chain rule for
 * the upload staging directory. Replaces the broad-group name deny-list as the security assurance.
 * <p>
 * <b>Supported account model</b> (explicit, by SID; no group resolution): a principal is trusted only if its SID is
 * LocalSystem ({@code S-1-5-18}), BUILTIN\Administrators ({@code S-1-5-32-544}), NT SERVICE\TrustedInstaller
 * ({@code S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464}), the two ADR-0010 virtual service accounts
 * that share the staging directory (NT SERVICE\GenealogyArchiveWeb and NT SERVICE\GenealogyArchiveWorker, SIDs derived
 * from the service names) or this process's own user SID. Every other principal - a named user, any other group, a nested or aliased group, a capability SID - is
 * untrusted, whatever its name; names are never compared (they are localized), so no English-name table is involved.
 * <p>
 * <b>Rule</b>, for every component of the chain from the drive root to the staging directory (and for the staging
 * directory itself when it exists), evaluated on each use:
 * <ul>
 *   <li>no component is a link, junction or other reparse point, or not a directory;</li>
 *   <li>the owner is trusted (owner implicitly holds WRITE_DAC);</li>
 *   <li>no ALLOW entry that applies to the object itself (explicit or inherited; inherit-only entries apply only to
 *       future children, which are themselves checked) grants an untrusted principal DELETE, WRITE_DAC, WRITE_OWNER or
 *       DELETE_CHILD (DELETE on a child or DELETE_CHILD on its parent allows replacing the child);</li>
 *   <li>creation authority: when the next component (the staging directory) does not exist, no untrusted principal
 *       may add a subdirectory or file to its parent (it could plant the directory first);</li>
 *   <li>the staging directory itself: no untrusted principal holds any write-capable right (add file or subdirectory,
 *       write data or attributes, delete, delete child, change permissions or owner);</li>
 *   <li>an entry, right or descriptor the rule cannot interpret is a problem (fail closed).</li>
 * </ul>
 * D4-42 FC-03: owner SID and DACL come from ONE native security descriptor of ONE opened object
 * ({@link WindowsSecurityHelper}); each component is observed twice and must not change; nothing is cached. The owner is
 * the {@code O:} SID of that same descriptor (no join with the JDK's projection). The object identity is the volume
 * serial number and the full 64-bit file index (including the NTFS sequence number) from the same handle (D4-42 FC-03:
 * the native structure is declared with its exact 52-byte layout). Supported placement: any configured staging path
 * whose whole chain satisfies the rule (the installer's installation-local staging directory does; a custom path that
 * does not is refused).
 * <p>
 * <b>Validate-to-use.</b> Fresh native observation at each use and the double observation within a check do not, by
 * themselves, exclude every race between validation and use. The exclusion rests on the verified chain: no untrusted
 * principal holds replacement or creation authority over any component, and trusted administrators do not edit the
 * chain's security while security-sensitive operations run (the approved quiescence boundary, which does not cover
 * ordinary misconfiguration). Dedicated controls: {@code WindowsNativeDescriptorControlTest} and the FC-03 cases of
 * {@code StagingAreaTest}.
 */
public final class WindowsTrustedChain {

    public static final String SYSTEM = "S-1-5-18";
    public static final String ADMINISTRATORS = "S-1-5-32-544";
    public static final String TRUSTED_INSTALLER = "S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464";

    /** SDDL SID aliases that may appear in an icacls /save DACL, mapped to their SIDs. */
    private static final Map<String, String> ALIASES = Map.ofEntries(Map.entry("SY", SYSTEM), Map.entry("BA", ADMINISTRATORS),
            Map.entry("BU", "S-1-5-32-545"), Map.entry("BG", "S-1-5-32-546"), Map.entry("PU", "S-1-5-32-547"),
            Map.entry("WD", "S-1-1-0"), Map.entry("AU", "S-1-5-11"), Map.entry("IU", "S-1-5-4"), Map.entry("NU", "S-1-5-2"),
            Map.entry("SU", "S-1-5-6"), Map.entry("NS", "S-1-5-20"), Map.entry("LS", "S-1-5-19"), Map.entry("CO", "S-1-3-0"),
            Map.entry("CG", "S-1-3-1"), Map.entry("OW", "S-1-3-4"), Map.entry("AC", "S-1-15-2-1"), Map.entry("AN", "S-1-5-7"),
            Map.entry("RD", "S-1-5-32-555"), Map.entry("RU", "S-1-5-32-554"), Map.entry("BO", "S-1-5-32-551"),
            Map.entry("SO", "S-1-5-32-549"), Map.entry("AO", "S-1-5-32-548"), Map.entry("NO", "S-1-5-32-556"),
            Map.entry("PS", "S-1-5-10"), Map.entry("RC", "S-1-5-12"), Map.entry("WR", "S-1-5-33"), Map.entry("LW", "S-1-16-4096"),
            Map.entry("ME", "S-1-16-8192"), Map.entry("HI", "S-1-16-12288"), Map.entry("SI", "S-1-16-16384"));

    // Access-mask bits (directory meanings).
    static final int ADD_FILE = 0x2;
    static final int ADD_SUBDIRECTORY = 0x4;
    static final int WRITE_EA = 0x10;
    static final int DELETE_CHILD = 0x40;
    static final int WRITE_ATTRIBUTES = 0x100;
    static final int DELETE = 0x10000;
    static final int WRITE_DAC = 0x40000;
    static final int WRITE_OWNER = 0x80000;
    static final int GENERIC_ALL = 0x10000000;
    static final int GENERIC_WRITE = 0x40000000;
    static final int REPLACE = DELETE | WRITE_DAC | WRITE_OWNER | DELETE_CHILD;
    static final int CREATE = ADD_FILE | ADD_SUBDIRECTORY;
    static final int WRITE_ANY = CREATE | WRITE_EA | WRITE_ATTRIBUTES | REPLACE;

    private static final Map<String, Integer> RIGHTS = Map.ofEntries(Map.entry("FA", 0x1F01FF), Map.entry("FR", 0x120089),
            Map.entry("FW", 0x120116), Map.entry("FX", 0x1200A0), Map.entry("GA", GENERIC_ALL), Map.entry("GW", GENERIC_WRITE),
            Map.entry("GR", 0x80000000), Map.entry("GX", 0x20000000), Map.entry("SD", DELETE), Map.entry("RC", 0x20000),
            Map.entry("WD", WRITE_DAC), Map.entry("WO", WRITE_OWNER),
            // Directory-service aliases icacls emits for file rights (e.g. "DCLCRPCR"): bit-for-bit the same mask bits.
            Map.entry("CC", 0x1), Map.entry("DC", ADD_FILE), Map.entry("LC", ADD_SUBDIRECTORY), Map.entry("SW", 0x8),
            Map.entry("RP", WRITE_EA), Map.entry("WP", 0x20), Map.entry("DT", DELETE_CHILD), Map.entry("LO", 0x80),
            Map.entry("CR", WRITE_ATTRIBUTES));

    /** The ADR-0010 virtual service accounts (NT SERVICE\GenealogyArchiveWeb, ...Worker) share the staging directory. */
    public static final List<String> SERVICE_NAMES = List.of("GenealogyArchiveWeb", "GenealogyArchiveWorker");

    /**
     * The SID of a virtual service account: {@code S-1-5-80-} followed by the SHA-1 of the upper-case service name
     * (UTF-16LE) read as five little-endian 32-bit values (the Windows service-SID derivation; it reproduces
     * TrustedInstaller's SID). Public for tests.
     */
    public static String serviceSid(String serviceName) {
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-1")
                    .digest(serviceName.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_16LE));
            StringBuilder b = new StringBuilder("S-1-5-80");
            java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(h).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < 5; i++) {
                b.append('-').append(Integer.toUnsignedLong(bb.getInt()));
            }
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The supported trusted SIDs for a process whose own user SID is {@code own}. */
    public static Set<String> trustedSids(String own) {
        Set<String> t = new java.util.HashSet<>(Set.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER, own));
        SERVICE_NAMES.forEach(n -> t.add(serviceSid(n)));
        return Set.copyOf(t);
    }

    /** One DACL entry: allow or deny, inherit-only, the effective mask and the SID. */
    public record Ace(boolean allow, boolean inheritOnly, int mask, String sid) {
    }

    /** A parsed DACL, or the reason it is not interpretable. */
    public record Dacl(List<Ace> aces, boolean protectedDacl, String problem) {
    }

    private static final Pattern ACE = Pattern.compile("\\(([^;()]*);([^;()]*);([^;()]*);([^;()]*);([^;()]*);([^;()]*)\\)");
    private static final Pattern SID = Pattern.compile("S-1-[0-9]+(-[0-9]+)+");

    private WindowsTrustedChain() {
    }

    /** Parses the DACL part ({@code D:...}) of an SDDL string with the fixed aliases only. Pure; public for tests. */
    public static Dacl parse(String sddl) {
        return parse(sddl, Map.of());
    }

    /**
     * As {@link #parse(String)}, with machine-relative aliases ({@code LA}: the built-in local Administrator, RID 500;
     * {@code LG}: the built-in Guest, RID 501) resolved from {@code machineAliases} when the machine SID is known.
     */
    public static Dacl parse(String sddl, Map<String, String> machineAliases) {
        if (sddl == null) {
            return new Dacl(List.of(), false, "no security descriptor");
        }
        String s = sddl.strip();
        int d = s.indexOf("D:");
        if (d < 0) {
            return new Dacl(List.of(), false, "no DACL in the security descriptor (a NULL DACL grants everyone everything)");
        }
        String body = s.substring(d + 2);
        int end = body.indexOf("S:");
        if (end >= 0) {
            body = body.substring(0, end);
        }
        int open = body.indexOf('(');
        String flags = open < 0 ? body : body.substring(0, open);
        boolean prot = flags.contains("P");
        if (flags.contains("NO_ACCESS_CONTROL")) {
            return new Dacl(List.of(), prot, "NULL DACL (everyone has full access)");
        }
        List<Ace> aces = new ArrayList<>();
        String rest = open < 0 ? "" : body.substring(open);
        Matcher m = ACE.matcher(rest);
        int pos = 0;
        while (m.find()) {
            if (m.start() != pos) {
                return new Dacl(List.of(), prot, "unparseable DACL text at offset " + pos);
            }
            pos = m.end();
            String type = m.group(1);
            if (!type.equals("A") && !type.equals("D")) {
                return new Dacl(List.of(), prot, "unsupported entry type " + type + " (object, callback or audit entry)");
            }
            if (!m.group(5).isEmpty() || !m.group(4).isEmpty()) {
                return new Dacl(List.of(), prot, "unsupported object entry (object GUIDs present)");
            }
            Integer mask = mask(m.group(3));
            if (mask == null) {
                return new Dacl(List.of(), prot, "uninterpretable rights '" + m.group(3) + "'");
            }
            String sid = m.group(6);
            if (ALIASES.containsKey(sid)) {
                sid = ALIASES.get(sid);
            } else if (machineAliases.containsKey(sid)) {
                sid = machineAliases.get(sid);
            } else if (!SID.matcher(sid).matches()) {
                return new Dacl(List.of(), prot, "uninterpretable trustee '" + sid + "'");
            }
            String aceFlags = m.group(2);
            if (aceFlags.length() % 2 != 0) {
                return new Dacl(List.of(), prot, "uninterpretable entry flags '" + aceFlags + "'");
            }
            for (int i = 0; i < aceFlags.length(); i += 2) {
                if (!Set.of("OI", "CI", "NP", "IO", "ID", "SA", "FA").contains(aceFlags.substring(i, i + 2))) {
                    return new Dacl(List.of(), prot, "uninterpretable entry flags '" + aceFlags + "'");
                }
            }
            aces.add(new Ace(type.equals("A"), aceFlags.contains("IO"), mask, sid));
        }
        if (pos != rest.length()) {
            return new Dacl(List.of(), prot, "unparseable DACL text at offset " + pos);
        }
        return new Dacl(aces, prot, null);
    }

    private static Integer mask(String rights) {
        if (rights.startsWith("0x") || rights.startsWith("0X")) {
            try {
                return (int) Long.parseLong(rights.substring(2), 16);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (rights.length() % 2 != 0) {
            return null;
        }
        int m = 0;
        for (int i = 0; i < rights.length(); i += 2) {
            Integer r = RIGHTS.get(rights.substring(i, i + 2));
            if (r == null) {
                return null;
            }
            m |= r;
        }
        return m;
    }

    /** A generic right grants every right it maps to (conservatively, generic write includes delete-child). */
    private static int effective(int mask) {
        int m = mask;
        if ((mask & GENERIC_ALL) != 0) {
            m |= WRITE_ANY;
        }
        if ((mask & GENERIC_WRITE) != 0) {
            m |= CREATE | WRITE_EA | WRITE_ATTRIBUTES | DELETE_CHILD;
        }
        return m;
    }

    /**
     * The problems of one component's DACL for an untrusted principal holding any right in {@code dangerous}. Pure;
     * public for tests. {@code ownerTrusted} decides OWNER RIGHTS entries.
     */
    public static List<String> daclProblems(String component, Dacl dacl, Set<String> trusted, int dangerous, boolean ownerTrusted) {
        List<String> problems = new ArrayList<>();
        if (dacl.problem() != null) {
            problems.add(component + ": " + dacl.problem());
            return problems;
        }
        for (Ace a : dacl.aces()) {
            if (!a.allow() || a.inheritOnly()) {
                continue; // deny entries only restrict; inherit-only entries apply to future children (checked themselves)
            }
            int granted = effective(a.mask()) & dangerous;
            if (granted == 0) {
                continue;
            }
            boolean ok = trusted.contains(a.sid()) || (a.sid().equals("S-1-3-4") && ownerTrusted);
            if (!ok) {
                problems.add(component + ": untrusted principal " + a.sid() + " holds " + describe(granted));
            }
        }
        return problems;
    }

    static String describe(int bits) {
        List<String> n = new ArrayList<>();
        if ((bits & ADD_FILE) != 0) {
            n.add("add-file/write-data");
        }
        if ((bits & ADD_SUBDIRECTORY) != 0) {
            n.add("add-subdirectory/append");
        }
        if ((bits & (WRITE_EA | WRITE_ATTRIBUTES)) != 0) {
            n.add("write-attributes");
        }
        if ((bits & DELETE_CHILD) != 0) {
            n.add("delete-child");
        }
        if ((bits & DELETE) != 0) {
            n.add("delete");
        }
        if ((bits & WRITE_DAC) != 0) {
            n.add("change-permissions");
        }
        if ((bits & WRITE_OWNER) != 0) {
            n.add("take-ownership");
        }
        return String.join(",", n);
    }

    // ---- the real host (D4-42 FC-03) -----------------------------------------------------------------------------

    /** The owner SID of an SDDL descriptor ({@code O:} part), resolving aliases; null when absent or uninterpretable. */
    public static String ownerSid(String sddl, Map<String, String> machineAliases) {
        if (sddl == null || !sddl.startsWith("O:")) {
            return null;
        }
        int end = sddl.length();
        for (String k : List.of("G:", "D:", "S:")) {
            int i = sddl.indexOf(k, 2);
            if (i >= 0 && i < end) {
                end = i;
            }
        }
        String o = sddl.substring(2, end);
        if (ALIASES.containsKey(o)) {
            return ALIASES.get(o);
        }
        if (machineAliases.containsKey(o)) {
            return machineAliases.get(o);
        }
        return SID.matcher(o).matches() ? o : null;
    }

    /** The result of one check: problems, and the identity and descriptor of every observed component. */
    public record Check(List<String> problems, Map<Path, String> identities) {
        public boolean ok() {
            return problems.isEmpty();
        }
    }

    private static final java.time.Duration OBSERVATION = java.time.Duration.ofSeconds(10);

    /** The candidate OS PowerShell proposed by the environment (a proposal only; its identity is verified). */
    public static Path powershellCandidate(String root, String windir) {
        if (root == null || windir == null || !root.equalsIgnoreCase(windir) || !root.matches("(?i)[A-Z]:\\\\[^\\\\/:*?\"<>|]+")) {
            return null;
        }
        return Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
    }

    /** Problems of the chain for {@code stagingDir} (absent: creation authority on its parent). See the class comment. */
    public static List<String> problems(Path stagingDir) {
        return check(stagingDir).problems();
    }

    /**
     * The trusted-chain rule on this host, from authoritative native observations only. Every component from the drive
     * root to the staging directory (or its parent when absent) is observed twice through one opened handle each time;
     * the two observations must agree (object identity and descriptor), so a replacement or descriptor change during the
     * check is refused. No result is cached.
     */
    public static Check check(Path stagingDir) {
        Optional<String> own = ownSid();
        if (own.isEmpty()) {
            return new Check(List.of("this process's own SID cannot be established"), Map.of());
        }
        return check(stagingDir, trustedSids(own.get()), machineAliases(), false);
    }

    /**
     * The services' principal model, for the installer's admission check (D4-43 CP-01, GAS-P4-026). This is the rule the
     * two ADR-0010 services apply at run time, evaluated from another account. Trusted: SYSTEM, Administrators,
     * TrustedInstaller and the two service SIDs only. The calling account is NOT trusted, even when it is the installing
     * administrator. Machine-relative SDDL aliases ({@code LA}, {@code LG}) stay uninterpretable, exactly as for a
     * virtual service account, which cannot resolve them. So an installer cannot admit a tree, for example one owned by
     * the individual administrator who created it, that the services would then refuse. The native observation is the
     * same as at run time ({@link WindowsSecurityHelper}, one handle per observation, observed twice).
     */
    public static Check checkForServices(Path stagingDir) {
        return check(stagingDir, serviceModel(), Map.of(), false);
    }

    /**
     * The installer's preflight form of {@link #checkForServices} for objects that already exist (D4-43 CP-01). Every
     * EXISTING component from the drive root to {@code dir} must be an ordinary directory with a trusted owner and no
     * untrusted replacement right (DELETE, WRITE_DAC, WRITE_OWNER, DELETE_CHILD). Missing components are not observed:
     * the installer creates them itself with an explicit protected descriptor and verifies them afterwards. Creation
     * authority of an untrusted principal over the deepest existing component is therefore not refused here, whereas
     * the runtime's own creation path refuses it.
     */
    public static Check checkExistingForServices(Path dir) {
        return check(dir, serviceModel(), Map.of(), true);
    }

    /** D4-44 CP-01: the application tree holds at most this many entries; more is refused (bounded observation). */
    static final int MAX_APPLICATION_ENTRIES = 256;

    /**
     * D4-44 CP-01 (D4-43-IR-01): admission of the Windows application directory (AppDir) before any privileged use of it
     * by the installer (copying or replacing the application JAR, WinSW wrappers and their XML, applying permissions,
     * registering services, and anything the services later execute from it).
     * <p>
     * <b>Executable trust</b>, as for the system PowerShell ({@link #executableProblems}): SYSTEM, Administrators and
     * TrustedInstaller only. The two ADR-0010 service accounts and the calling account are untrusted here, so neither
     * service may own or hold any write-capable right over application code. Machine-relative aliases stay
     * uninterpretable (fail closed).
     * <ul>
     *   <li>Every EXISTING component from the drive root to AppDir (or to its deepest existing ancestor when AppDir is
     *       missing): an ordinary directory, no reparse point, a trusted owner, no untrusted replacement right (DELETE,
     *       WRITE_DAC, WRITE_OWNER, DELETE_CHILD) and, except at the drive root, no untrusted creation right (an
     *       untrusted principal able to create in a parent could plant a missing component or a sibling the installer
     *       would use).</li>
     *   <li>An existing AppDir: no untrusted write-capable right at all, and every entry below it (files and
     *       directories, recursively; at most {@value #MAX_APPLICATION_ENTRIES}) is no reparse point, has a trusted owner
     *       and grants no untrusted principal any write-capable right. An entry the installer does not write, for example
     *       a planted library next to a wrapper, is admitted only under the same rule.</li>
     *   <li>Every observed object is observed twice through the native helper (one handle; owner and DACL from one
     *       descriptor; volume serial and 64-bit file index); a change between the observations, or a change of any
     *       directory's entry names, is refused.</li>
     * </ul>
     * A missing AppDir is created by the installer itself with a protected descriptor and verified afterwards; this check
     * is then repeated over the completed tree before any service is registered. Read-only. The trusted-administrator
     * quiescence boundary of the class comment applies unchanged.
     */
    public static Check checkApplication(Path appDir) {
        Set<String> osTrusted = Set.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER);
        List<String> problems = new ArrayList<>();
        Map<Path, String> ids = new java.util.LinkedHashMap<>();
        Path candidate = powershellCandidate(System.getenv("SystemRoot"), System.getenv("windir"));
        try {
            String image = WindowsSecurityHelper.selfImage(candidate, OBSERVATION.multipliedBy(6));
            problems.addAll(executableProblems(candidate, Path.of(image), osTrusted, Map.of()));
        } catch (IOException | RuntimeException e) {
            problems.add("the system PowerShell is not established (" + e.getMessage() + ")");
            return new Check(problems, ids);
        }
        if (!problems.isEmpty()) {
            return new Check(problems, ids);
        }
        Path abs = appDir.toAbsolutePath().normalize();
        Path deepest = abs;
        while (deepest != null && !Files.exists(deepest, LinkOption.NOFOLLOW_LINKS)) {
            deepest = deepest.getParent();
        }
        if (deepest == null) {
            return new Check(List.of(abs + ": no component of the path exists (no volume root)"), ids);
        }
        List<Path> chain = new ArrayList<>();
        for (Path q = deepest; q != null; q = q.getParent()) {
            chain.add(0, q);
        }
        Map<Path, WindowsSecurityHelper.Observation> first = new java.util.LinkedHashMap<>();
        Map<Path, List<String>> listings = new java.util.LinkedHashMap<>();
        for (Path q : chain) {
            boolean isApp = q.equals(abs);
            int rights = isApp ? WRITE_ANY : q.getParent() == null ? REPLACE : REPLACE | CREATE;
            try {
                WindowsSecurityHelper.Observation o = WindowsSecurityHelper.describe(candidate, q, OBSERVATION);
                first.put(q, o);
                problems.addAll(objectProblems(q.toString(), o, osTrusted, Map.of(), rights, true));
            } catch (IOException | RuntimeException e) {
                problems.add(q + ": security descriptor cannot be observed (" + e.getMessage() + ")");
            }
        }
        if (deepest.equals(abs) && problems.isEmpty()) {
            java.util.ArrayDeque<Path> dirs = new java.util.ArrayDeque<>(List.of(abs));
            while (!dirs.isEmpty() && problems.isEmpty()) {
                Path dir = dirs.removeFirst();
                List<String> names;
                try {
                    names = list(dir);
                } catch (IOException | RuntimeException e) {
                    problems.add(dir + ": entries cannot be enumerated (" + e.getMessage() + ")");
                    break;
                }
                listings.put(dir, names);
                for (String n : names) {
                    if (first.size() >= chain.size() + MAX_APPLICATION_ENTRIES) {
                        problems.add(abs + ": more than " + MAX_APPLICATION_ENTRIES + " entries (refused; bounded observation)");
                        break;
                    }
                    Path child = dir.resolve(n);
                    try {
                        WindowsSecurityHelper.Observation o = WindowsSecurityHelper.describe(candidate, child, OBSERVATION);
                        first.put(child, o);
                        problems.addAll(objectProblems(child.toString(), o, osTrusted, Map.of(), WRITE_ANY, o.directory()));
                        if (o.directory() && !o.reparsePoint()) {
                            dirs.addLast(child);
                        }
                    } catch (IOException | RuntimeException e) {
                        problems.add(child + ": security descriptor cannot be observed (" + e.getMessage() + ")");
                    }
                }
            }
        }
        // The second pass: the same objects, descriptors and directory entries (validate-to-use window of the check).
        for (var e : first.entrySet()) {
            try {
                WindowsSecurityHelper.Observation again = WindowsSecurityHelper.describe(candidate, e.getKey(), OBSERVATION);
                if (!again.equals(e.getValue())) {
                    problems.add(e.getKey() + ": the object or its descriptor changed during the check");
                }
                ids.put(e.getKey(), again.identity() + "|" + again.sddl());
            } catch (IOException | RuntimeException x) {
                problems.add(e.getKey() + ": security descriptor cannot be observed again (" + x.getMessage() + ")");
            }
        }
        for (var e : listings.entrySet()) {
            try {
                if (!list(e.getKey()).equals(e.getValue())) {
                    problems.add(e.getKey() + ": its entries changed during the check");
                }
            } catch (IOException | RuntimeException x) {
                problems.add(e.getKey() + ": entries cannot be enumerated again (" + x.getMessage() + ")");
            }
        }
        return new Check(problems, ids);
    }

    /** The sorted entry names of a directory (not following links; the directory itself was observed as no reparse point). */
    private static List<String> list(Path dir) throws IOException {
        List<String> names = new ArrayList<>();
        try (var stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                names.add(p.getFileName().toString());
            }
        }
        names.sort(null);
        return names;
    }

    private static Set<String> serviceModel() {
        Set<String> t = new java.util.HashSet<>(Set.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER));
        SERVICE_NAMES.forEach(n -> t.add(serviceSid(n)));
        return Set.copyOf(t);
    }

    private static Check check(Path stagingDir, Set<String> trusted, Map<String, String> aliases, boolean existingOnly) {
        List<String> problems = new ArrayList<>();
        Map<Path, String> ids = new java.util.LinkedHashMap<>();
        Path candidate = powershellCandidate(System.getenv("SystemRoot"), System.getenv("windir"));
        try {
            String image = WindowsSecurityHelper.selfImage(candidate, OBSERVATION.multipliedBy(6));
            problems.addAll(executableProblems(candidate, Path.of(image), trusted, aliases));
        } catch (IOException | RuntimeException e) {
            problems.add("the system PowerShell is not established (" + e.getMessage() + ")");
            return new Check(problems, ids);
        }
        if (!problems.isEmpty()) {
            return new Check(problems, ids);
        }
        Path abs = stagingDir.toAbsolutePath().normalize();
        boolean stagingExists = java.nio.file.Files.exists(abs, java.nio.file.LinkOption.NOFOLLOW_LINKS);
        Path deepest = stagingExists ? abs : abs.getParent();
        if (existingOnly) {
            while (deepest != null && !java.nio.file.Files.exists(deepest, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                deepest = deepest.getParent();
            }
        }
        List<Path> chain = new ArrayList<>();
        for (Path q = deepest; q != null; q = q.getParent()) {
            chain.add(0, q);
        }
        Map<Path, WindowsSecurityHelper.Observation> first = new java.util.LinkedHashMap<>();
        for (int i = 0; i < chain.size(); i++) {
            Path q = chain.get(i);
            boolean isStaging = !existingOnly && stagingExists && i == chain.size() - 1;
            boolean nextAbsent = !existingOnly && !stagingExists && i == chain.size() - 1;
            try {
                WindowsSecurityHelper.Observation o = WindowsSecurityHelper.describe(candidate, q, OBSERVATION);
                first.put(q, o);
                problems.addAll(objectProblems(q.toString(), o, trusted, aliases,
                        isStaging ? WRITE_ANY : nextAbsent ? (REPLACE | CREATE) : REPLACE, true));
            } catch (IOException | RuntimeException e) {
                problems.add(q + ": security descriptor cannot be observed (" + e.getMessage() + ")");
            }
        }
        // The second pass: the same objects with the same descriptors (validate-to-use window of the check itself).
        for (var e : first.entrySet()) {
            try {
                WindowsSecurityHelper.Observation again = WindowsSecurityHelper.describe(candidate, e.getKey(), OBSERVATION);
                if (!again.equals(e.getValue())) {
                    problems.add(e.getKey() + ": the object or its descriptor changed during the check");
                }
                ids.put(e.getKey(), again.identity() + "|" + again.sddl());
            } catch (IOException | RuntimeException x) {
                problems.add(e.getKey() + ": security descriptor cannot be observed again (" + x.getMessage() + ")");
            }
        }
        return new Check(problems, ids);
    }

    /** Problems of one observed object: reparse point, type, owner and dangerous rights. Pure; public for tests. */
    public static List<String> objectProblems(String name, WindowsSecurityHelper.Observation o, Set<String> trusted,
                                              Map<String, String> aliases, int dangerous, boolean directory) {
        List<String> problems = new ArrayList<>();
        if (o.reparsePoint()) {
            problems.add(name + " is a reparse point (link or junction)");
            return problems;
        }
        if (o.directory() != directory) {
            problems.add(name + (directory ? " is not a directory" : " is a directory"));
            return problems;
        }
        String owner = ownerSid(o.sddl(), aliases);
        boolean ownerTrusted = owner != null && trusted.contains(owner);
        if (!ownerTrusted) {
            problems.add(name + ": owner " + (owner == null ? "not established" : owner) + " is not a trusted principal");
        }
        problems.addAll(daclProblems(name, parse(o.sddl(), aliases), trusted, dangerous, ownerTrusted));
        return problems;
    }

    /**
     * The helper's own image (the actual executable of the running helper, reported by the OS) must be the proposed
     * candidate, a regular file owned by TrustedInstaller, SYSTEM or Administrators with no untrusted write right, in a
     * directory chain with no untrusted replacement or creation right. Executable trust: SYSTEM, Administrators and
     * TrustedInstaller only (not the service accounts).
     */
    static List<String> executableProblems(Path candidate, Path image, Set<String> trusted, Map<String, String> aliases) throws IOException {
        List<String> problems = new ArrayList<>();
        if (candidate == null || !image.toString().equalsIgnoreCase(candidate.toString())) {
            problems.add("the running helper image " + image + " is not the proposed system PowerShell " + candidate);
            return problems;
        }
        Set<String> osTrusted = Set.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER);
        WindowsSecurityHelper.Observation f = WindowsSecurityHelper.describe(candidate, image, OBSERVATION);
        problems.addAll(objectProblems(image.toString(), f, osTrusted, aliases, WRITE_ANY, false));
        for (Path q = image.getParent(); q != null; q = q.getParent()) {
            // The drive root lets ordinary users create top-level folders: there only replacement rights are refused.
            int rights = q.getParent() == null ? REPLACE : REPLACE | CREATE;
            problems.addAll(objectProblems(q.toString(), WindowsSecurityHelper.describe(candidate, q, OBSERVATION), osTrusted,
                    aliases, rights, true));
        }
        return problems;
    }

    /**
     * Machine-relative aliases, resolvable only when this process runs as a LOCAL account (its domain is this computer):
     * then the account's domain SID is the machine SID. Otherwise empty (such aliases stay uninterpretable: refused).
     */
    static Map<String, String> machineAliases() {
        try {
            Class<?> nt = Class.forName("com.sun.security.auth.module.NTSystem");
            Object o = nt.getConstructor().newInstance();
            String domain = (String) nt.getMethod("getDomain").invoke(o);
            String domainSid = (String) nt.getMethod("getDomainSID").invoke(o);
            String computer = System.getenv("COMPUTERNAME");
            if (domain != null && computer != null && domain.equalsIgnoreCase(computer) && domainSid != null
                    && domainSid.matches("S-1-5-21-[0-9]+-[0-9]+-[0-9]+")) {
                return Map.of("LA", domainSid + "-500", "LG", domainSid + "-501");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // not resolvable: the aliases stay uninterpretable (fail closed)
        }
        return Map.of();
    }

    /** This process's user SID (JDK jdk.security.auth NTSystem, reached reflectively); empty when it cannot be read. */
    static Optional<String> ownSid() {
        try {
            Class<?> nt = Class.forName("com.sun.security.auth.module.NTSystem");
            String sid = (String) nt.getMethod("getUserSID").invoke(nt.getConstructor().newInstance());
            return sid != null && SID.matcher(sid).matches() ? Optional.of(sid) : Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }

    // ---- D4-45 CP-01 (D4-43-IR-01): application/data directory separation -------------------------------------------

    /**
     * D4-45 CP-01: the application directory and the data directory are disjoint, decided on their native identity
     * before the installer changes anything. Each path must be a plain absolute drive-letter path (no UNC, device or
     * extended-length prefix, no component ending in a dot or space, no stream syntax, no '/' separator); its deepest
     * existing component is resolved to its real path both following and not following links, and the two must agree
     * (a link, junction or substituted drive refuses); case and 8.3 short-name spellings are normalised by that
     * resolution. The canonical paths are compared case-insensitively and separator-aware: equal, AppDir inside DataDir
     * (including a writable data child such as logs) and DataDir inside AppDir are refused. Existing components are
     * also compared by file identity ({@link Files#isSameFile}). Read-only.
     */
    public static Check checkSeparation(String appDir, String dataDir) {
        List<String> syntax = new ArrayList<>();
        for (String[] x : new String[][] {{"AppDir", appDir}, {"DataDir", dataDir}}) {
            String why = pathSyntaxProblem(x[0], x[1]);
            if (why != null) {
                syntax.add(why);
            }
        }
        if (!syntax.isEmpty()) {
            return new Check(syntax, Map.of());
        }
        try {
            return checkSeparation(Path.of(appDir), Path.of(dataDir));
        } catch (java.nio.file.InvalidPathException e) {
            return new Check(List.of("AppDir/DataDir: unsupported path (" + e.getMessage() + ")"), Map.of());
        }
    }

    /** D4-45 CP-01: {@link #checkSeparation(String, String)} for parsed paths. */
    public static Check checkSeparation(Path appDir, Path dataDir) {
        List<String> problems = new ArrayList<>();
        Map<Path, String> ids = new java.util.LinkedHashMap<>();
        String a = canonicalDirectory(appDir, "AppDir", problems, ids);
        String d = canonicalDirectory(dataDir, "DataDir", problems, ids);
        if (a != null && d != null) {
            problems.addAll(separationProblems(a, d));
            if (problems.isEmpty()) {
                problems.addAll(identityOverlap(appDir.toAbsolutePath().normalize(), dataDir.toAbsolutePath().normalize()));
            }
        }
        return new Check(problems, ids);
    }

    /** D4-45 CP-01, pure: the overlap problems of two canonical absolute paths (case-insensitive, separator-aware). */
    public static List<String> separationProblems(String app, String data) {
        String x = separationKey(app);
        String y = separationKey(data);
        if (x.equals(y)) {
            return List.of("AppDir and DataDir are the same directory (" + app + "): the data grants would reach application code");
        }
        if (x.startsWith(y + "\\")) {
            return List.of("AppDir " + app + " lies inside DataDir " + data + ": the data grants (including writable children such as logs) would"
                    + " reach application code");
        }
        if (y.startsWith(x + "\\")) {
            return List.of("DataDir " + data + " lies inside AppDir " + app + ": application code and service-writable data would share a tree");
        }
        return List.of();
    }

    private static String separationKey(String p) {
        String s = p.toLowerCase(Locale.ROOT);
        while (s.endsWith("\\") && s.length() > 3) {
            s = s.substring(0, s.length() - 1);
        }
        return s.endsWith("\\") ? s.substring(0, s.length() - 1) : s;
    }

    /** D4-45 CP-01, pure: null when {@code raw} is a supported plain absolute local path, otherwise the refusal. */
    public static String pathSyntaxProblem(String label, String raw) {
        if (raw == null || raw.isEmpty()) {
            return label + ": no path";
        }
        if (raw.startsWith("\\\\") || raw.startsWith("//")) {
            return label + " " + raw + ": UNC, device or extended-length paths are unsupported";
        }
        if (raw.indexOf('/') >= 0) {
            return label + " " + raw + ": '/' separators are unsupported (ambiguous spelling)";
        }
        if (!raw.matches("[A-Za-z]:\\\\.*")) {
            return label + " " + raw + ": not an absolute drive-letter path";
        }
        String rest = raw.substring(3);
        if (rest.isEmpty()) {
            return label + " " + raw + ": a volume root is not a supported directory";
        }
        for (String c : rest.split("\\\\", -1)) {
            if (c.isEmpty() && !rest.endsWith("\\")) {
                return label + " " + raw + ": empty path component";
            }
            if (c.equals(".") || c.equals("..")) {
                return label + " " + raw + ": relative component '" + c + "'";
            }
            if (!c.isEmpty() && (c.endsWith(".") || c.endsWith(" "))) {
                return label + " " + raw + ": component '" + c + "' ends with a dot or space (Windows aliases it)";
            }
            if (c.indexOf(':') >= 0 || c.indexOf('*') >= 0 || c.indexOf('?') >= 0) {
                return label + " " + raw + ": stream, device or wildcard syntax in '" + c + "'";
            }
        }
        return null;
    }

    private static String canonicalDirectory(Path p, String label, List<String> problems, Map<Path, String> ids) {
        String syntax = pathSyntaxProblem(label, p.toString());
        if (syntax != null) {
            problems.add(syntax);
            return null;
        }
        Path abs = p.toAbsolutePath().normalize();
        Path deepest = abs;
        List<String> missing = new ArrayList<>();
        while (deepest != null && !Files.exists(deepest, LinkOption.NOFOLLOW_LINKS)) {
            if (deepest.getFileName() != null) {
                missing.add(0, deepest.getFileName().toString());
            }
            deepest = deepest.getParent();
        }
        if (deepest == null) {
            problems.add(label + " " + abs + ": no component of the path exists (no volume root)");
            return null;
        }
        Path followed;
        Path direct;
        try {
            followed = deepest.toRealPath();
            direct = deepest.toRealPath(LinkOption.NOFOLLOW_LINKS);
        } catch (IOException | RuntimeException e) {
            problems.add(label + " " + deepest + ": native path identity not established (" + e.getMessage() + ")");
            return null;
        }
        if (!followed.toString().equalsIgnoreCase(direct.toString())) {
            problems.add(label + " " + abs + ": reached through a reparse point (link or junction) or a substituted drive (resolves to " + followed + "): refused");
            return null;
        }
        if (followed.getRoot() == null || abs.getRoot() == null || !followed.getRoot().toString().equalsIgnoreCase(abs.getRoot().toString())) {
            problems.add(label + " " + abs + ": the volume is reached through an aliased drive (resolves to " + followed + "): refused");
            return null;
        }
        Path full = followed;
        for (String m : missing) {
            full = full.resolve(m);
        }
        ids.put(full, label + " (canonical; existing component " + followed + ")");
        return full.toString();
    }

    private static List<String> identityOverlap(Path app, Path data) {
        List<String> problems = new ArrayList<>();
        try {
            if (Files.exists(data, LinkOption.NOFOLLOW_LINKS)) {
                for (Path q = app; q != null; q = q.getParent()) {
                    if (Files.exists(q, LinkOption.NOFOLLOW_LINKS) && Files.isSameFile(q, data)) {
                        problems.add(q.equals(app) ? "AppDir " + app + " is the same directory as DataDir " + data + " (file identity)"
                                : "AppDir " + app + " lies inside DataDir " + data + " (file identity of " + q + ")");
                    }
                }
            }
            if (Files.exists(app, LinkOption.NOFOLLOW_LINKS)) {
                for (Path q = data.getParent(); q != null; q = q.getParent()) {
                    if (Files.exists(q, LinkOption.NOFOLLOW_LINKS) && Files.isSameFile(q, app)) {
                        problems.add("DataDir " + data + " lies inside AppDir " + app + " (file identity of " + q + ")");
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            problems.add("the file identity of AppDir " + app + " and DataDir " + data + " cannot be compared (" + e.getMessage() + ")");
        }
        return problems;
    }

    /** For evidence. */
    public static String model() {
        return "trusted SIDs " + List.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER) + " + ADR-0010 services + own "
                + ownSid().orElse("unknown") + "; native helper (one handle per observation, owner+DACL from one descriptor)";
    }
}
