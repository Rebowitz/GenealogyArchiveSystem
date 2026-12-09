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
 * The access-control list is read in SDDL form (SIDs and language-independent aliases) by the operating system's own
 * {@code %SystemRoot%\System32\icacls.exe /save}, used only when SystemRoot agrees with windir and every path
 * component to it is an ordinary directory or file. The owner is the Java-reported principal, trusted only when it is
 * identical (same SID, compared by the platform) to the principal of an entry whose SID is trusted (entries of the OS
 * System32 directory and of the chain, mapped in DACL order; a count mismatch is refused), or to the owner of a file
 * this process creates. Supported placement: any configured staging path whose whole chain satisfies the rule
 * (the installer's installation-local staging directory does; a custom path that does not is refused).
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

    // ---- the real host --------------------------------------------------------------------------------------------

    /**
     * Problems of the chain for {@code stagingDir} on this Windows host (empty when the rule holds). {@code stagingDir}
     * may be absent (creation authority is then checked on its parent).
     */
    public static List<String> problems(Path stagingDir) {
        List<String> problems = new ArrayList<>();
        Optional<String> own = ownSid();
        if (own.isEmpty()) {
            problems.add("this process's own SID cannot be established");
            return problems;
        }
        Set<String> trusted = trustedSids(own.get());
        Path icacls = icacls(System.getenv("SystemRoot"), System.getenv("windir"));
        if (icacls == null) {
            problems.add("the system icacls.exe is not established (SystemRoot/windir disagree, or a component is a link)");
            return problems;
        }
        // Java principals known to carry a trusted SID: mapped index-for-index from the DACLs of the OS System32
        // directory (holds TrustedInstaller, SYSTEM, Administrators) and of each chain component, plus the owner of an
        // object this process creates.
        Set<UserPrincipal> trustedPrincipals;
        try {
            trustedPrincipals = new java.util.HashSet<>(basePrincipals(icacls, trusted));
        } catch (IOException | RuntimeException e) {
            problems.add("the trusted principals of " + icacls.getParent() + " cannot be read (" + e.getClass().getSimpleName() + ")");
            return problems;
        }
        Path abs = stagingDir.toAbsolutePath().normalize();
        boolean stagingExists = Files.exists(abs, LinkOption.NOFOLLOW_LINKS);
        List<Path> chain = new ArrayList<>();
        for (Path p = stagingExists ? abs : abs.getParent(); p != null; p = p.getParent()) {
            chain.add(0, p);
        }
        for (int i = 0; i < chain.size(); i++) {
            Path p = chain.get(i);
            boolean isStaging = stagingExists && i == chain.size() - 1;
            boolean nextAbsent = !stagingExists && i == chain.size() - 1;
            try {
                if (p.getParent() != null) {
                    BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                    if (a.isSymbolicLink() || a.isOther() || !a.isDirectory() || SafeFiles.isWindowsReparsePoint(p)) {
                        problems.add(p + " is a link, junction or not a directory");
                        continue;
                    }
                }
                UserPrincipal owner = Files.getOwner(p, LinkOption.NOFOLLOW_LINKS);
                AclFileAttributeView view = Files.getFileAttributeView(p, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                if (view == null) {
                    problems.add(p + ": permissions cannot be read");
                    continue;
                }
                List<java.nio.file.attribute.AclEntry> javaAcl = view.getAcl();
                Read r = CACHE.get(p);
                if (r == null || !r.owner().equals(owner) || !r.javaAcl().equals(javaAcl) || System.nanoTime() - r.at() > REFRESH_NANOS) {
                    Dacl dacl = parse(readDacl(icacls, p), machineAliases());
                    Set<UserPrincipal> mapped = new java.util.HashSet<>();
                    String mapping = dacl.problem() == null ? mapEntries(p, dacl, javaAcl, trusted, mapped) : null;
                    r = new Read(owner, javaAcl, dacl, mapping, Set.copyOf(mapped), System.nanoTime());
                    CACHE.put(p, r);
                }
                Dacl dacl = r.dacl();
                if (r.mappingProblem() != null) {
                    problems.add(r.mappingProblem());
                }
                trustedPrincipals.addAll(r.trustedPrincipals());
                boolean ownerTrusted = trustedPrincipals.contains(owner);
                if (!ownerTrusted) {
                    problems.add(p + ": owner " + owner.getName() + " is not a trusted principal");
                }
                int dangerous = isStaging ? WRITE_ANY : nextAbsent ? (REPLACE | CREATE) : REPLACE;
                problems.addAll(daclProblems(p.toString(), dacl, trusted, dangerous, ownerTrusted));
            } catch (IOException | RuntimeException e) {
                problems.add(p + ": access control cannot be read (" + e.getClass().getSimpleName() + ")");
            }
        }
        return problems;
    }

    /**
     * One SDDL read of a component, reused while the platform reports the same owner and the same access-control
     * entries (any change to the DACL's entries or the owner changes what the platform reports) and for at most
     * {@link #REFRESH_NANOS}; then the DACL is read again. Entry types the platform cannot show are refused when read
     * (count mismatch) and re-examined at least every refresh interval.
     */
    private record Read(UserPrincipal owner, List<java.nio.file.attribute.AclEntry> javaAcl, Dacl dacl, String mappingProblem,
                        Set<UserPrincipal> trustedPrincipals, long at) {
    }

    private static final long REFRESH_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final java.util.concurrent.ConcurrentHashMap<Path, Read> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Set<UserPrincipal> base;

    /** Trusted principals of the OS System32 DACL and this process's created-object owner (SID-to-principal facts). */
    private static Set<UserPrincipal> basePrincipals(Path icacls, Set<String> trusted) throws IOException {
        Set<UserPrincipal> b = base;
        if (b != null) {
            return b;
        }
        Path dir = icacls.getParent();
        Dacl d = parse(readDacl(icacls, dir), machineAliases());
        if (d.problem() != null) {
            throw new IOException(d.problem());
        }
        AclFileAttributeView view = Files.getFileAttributeView(dir, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        if (view == null) {
            throw new IOException("System32 permissions cannot be read");
        }
        Set<UserPrincipal> out = new java.util.HashSet<>();
        String m = mapEntries(dir, d, view.getAcl(), trusted, out);
        if (m != null) {
            throw new IOException(m);
        }
        createdObjectOwner().ifPresent(out::add);
        base = Set.copyOf(out);
        return base;
    }

    /** Adds the Java principals of trusted-SID entries (DACL order); a count mismatch is reported (unsupported entries). */
    private static String mapEntries(Path p, Dacl dacl, List<java.nio.file.attribute.AclEntry> javaAcl, Set<String> trusted,
                                     Set<UserPrincipal> out) {
        if (javaAcl.size() != dacl.aces().size()) {
            return p + ": the platform reports " + javaAcl.size() + " entries but the DACL has " + dacl.aces().size()
                    + " (unsupported entries)";
        }
        for (int k = 0; k < javaAcl.size(); k++) {
            if (trusted.contains(dacl.aces().get(k).sid())) {
                out.add(javaAcl.get(k).principal());
            }
        }
        return null;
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

    /** This process's user SID (JDK jdk.security.auth NTSystem); empty when it cannot be read. */
    static Optional<String> ownSid() {
        try {
            // jdk.security.auth NTSystem exists only in Windows JDK builds: reached reflectively (exported API).
            Class<?> nt = Class.forName("com.sun.security.auth.module.NTSystem");
            String sid = (String) nt.getMethod("getUserSID").invoke(nt.getConstructor().newInstance());
            return sid != null && SID.matcher(sid).matches() ? Optional.of(sid) : Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }

    /** The owner Windows assigns to objects this process creates. */
    private static Optional<UserPrincipal> createdObjectOwner() {
        try {
            Path t = Files.createTempFile("gas-owner", ".tmp");
            try {
                return Optional.of(Files.getOwner(t));
            } finally {
                Files.deleteIfExists(t);
            }
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** The OS icacls.exe, or null when it cannot be established. Public for tests. */
    public static Path icacls(String root, String windir) {
        if (root == null || windir == null || !root.equalsIgnoreCase(windir) || !root.matches("(?i)[A-Z]:\\\\[^\\\\/:*?\"<>|]+")) {
            return null;
        }
        Path cur = Path.of(root).getRoot();
        for (Path part : Path.of(root, "System32")) {
            cur = cur.resolve(part);
            if (!ordinary(cur, true)) {
                return null;
            }
        }
        Path exe = cur.resolve("icacls.exe");
        return ordinary(exe, false) ? exe : null;
    }

    private static boolean ordinary(Path p, boolean directory) {
        try {
            BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return !a.isSymbolicLink() && !a.isOther() && (directory ? a.isDirectory() : a.isRegularFile());
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** The SDDL DACL of {@code p}, read by {@code icacls p /save}. */
    private static String readDacl(Path icacls, Path p) throws IOException {
        Path dir = Files.createTempDirectory("gas-acl");
        Path out = dir.resolve("acl.txt");
        try {
            Process proc = new ProcessBuilder(icacls.toString(), p.toString(), "/save", out.toString(), "/Q")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!proc.waitFor(30, TimeUnit.SECONDS)) {
                proc.destroyForcibly();
                throw new IOException("icacls timed out");
            }
            if (proc.exitValue() != 0) {
                throw new IOException("icacls exited " + proc.exitValue());
            }
            String text = new String(Files.readAllBytes(out), StandardCharsets.UTF_16LE);
            String[] lines = text.replace("﻿", "").split("\r?\n");
            for (String l : lines) {
                if (l.startsWith("D:")) {
                    return l;
                }
            }
            throw new IOException("icacls produced no DACL line");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        } finally {
            Files.deleteIfExists(out);
            Files.deleteIfExists(dir);
        }
    }

    /** For evidence. */
    public static String model() {
        return "trusted SIDs " + List.of(SYSTEM, ADMINISTRATORS, TRUSTED_INSTALLER) + " + own " + ownSid().orElse("unknown")
                + "; icacls " + Optional.ofNullable(icacls(System.getenv("SystemRoot"), System.getenv("windir")))
                .map(x -> x.toString().toLowerCase(Locale.ROOT)).orElse("not established");
    }
}
