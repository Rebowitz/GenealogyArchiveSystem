package gateb.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * TEST-ONLY host preparation for process and fence runners, on authorized disposable hosts only (D4-37 AU-4; D4-38
 * GitHub cells). Linux steps use {@code sudo -n}. Nothing here touches anything outside the per-run directories it
 * creates, except creating the Linux service user {@value #LINUX_SERVICE_USER} if absent (the account the accepted
 * systemd units use).
 * <p>
 * Windows (D4-42 Decision 2, GAS-P4-021): every per-run directory is under one installer-shaped root,
 * {@code %ProgramData%\GenealogyArchive\GateB-H-<suffix>}, created with inheritance removed and owned by
 * Administrators: SYSTEM and Administrators full control; the two ADR-0010 service SIDs ({@code NT SERVICE\GenealogyArchiveWeb},
 * {@code NT SERVICE\GenealogyArchiveWorker}, derived by {@code sc.exe showsid}) read on the root. Each child directory
 * again has inheritance removed and grants exactly SYSTEM, Administrators and the rights its use needs to the two
 * service SIDs. No grant is made to Users, Authenticated Users, SERVICE, NETWORK SERVICE or any other SID.
 */
public final class HostSetup {

    public static final String LINUX_SERVICE_USER = "genealogy-archive";

    private final String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    private final List<Path> created = new ArrayList<>();
    private Path windowsRoot;
    private Path createdParent;
    private int windowsSeq;

    private static final java.util.Map<String, String> SIDS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The service SID of a service name ({@code sc.exe showsid}; deterministic, whether or not the service exists). */
    public static String serviceSid(String serviceName) throws IOException {
        String cached = SIDS.get(serviceName);
        if (cached != null) {
            return cached;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("SERVICE SID:\\s*(S-1-5-80(?:-\\d+){5})")
                .matcher(Launcher.run(List.of("sc.exe", "showsid", serviceName)));
        if (!m.find()) {
            throw new IOException("no service SID for " + serviceName);
        }
        SIDS.put(serviceName, m.group(1));
        return m.group(1);
    }

    /** icacls rights masks as SDDL access masks: full control, modify, read and execute. */
    private static String mask(String rights) {
        return switch (rights) {
            case "F" -> "FA";
            case "M" -> "0x1301bf";
            case "RX" -> "0x1200a9";
            default -> throw new IllegalArgumentException(rights);
        };
    }

    /**
     * Sets the complete descriptor of {@code d} with the OS tool ({@code icacls /restore} of an SDDL text): owner
     * Administrators, a protected DACL (inheritance removed) granting SYSTEM and Administrators full control, and the given
     * rights to the two ADR-0010 service SIDs (null for none). {@code inherit}: whether the service entries are inherited by
     * children ({@code OICI}) or apply to this directory only. The SDDL carries raw SIDs, so a service SID is granted before
     * its service is registered (icacls {@code /grant} cannot map an unregistered service SID).
     */
    public static void descriptor(Path d, String webRights, String workerRights, boolean inherit) throws IOException {
        String flags = inherit ? "OICI" : "";
        StringBuilder sddl = new StringBuilder("O:BAG:SYD:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)");
        if (webRights != null) {
            sddl.append("(A;").append(flags).append(';').append(mask(webRights)).append(";;;").append(serviceSid(Launcher.WEB)).append(')');
        }
        if (workerRights != null) {
            sddl.append("(A;").append(flags).append(';').append(mask(workerRights)).append(";;;").append(serviceSid(Launcher.WORKER)).append(')');
        }
        Path f = Files.createTempFile("gateb-acl", ".txt");
        try {
            Files.write(f, (String.valueOf((char) 0xFEFF) + d.getFileName() + "\r\n" + sddl + "\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
            Launcher.run(List.of("icacls", d.getParent().toString(), "/restore", f.toString()));
        } finally {
            Files.deleteIfExists(f);
        }
        // sd-20261210-35 (W16/W18): /restore applies the DACL but not the O: part. A creator whose default owner is its
        // own account (hosted runneradmin, RID 500) leaves owner LA, which a service-account observer cannot resolve
        // (refused, fail closed). The installer-shaped owner is the Administrators group, set explicitly.
        Launcher.run(List.of("icacls", d.toString(), "/setowner", "*S-1-5-32-544"));
    }

    /**
     * D4-46 Assignment 46 (HI-03): the installer-shaped owner (Administrators) on {@code d} and every object below it.
     * Objects this JVM creates take the token's default owner, which on hosted runners has been the individual
     * administrator account (sd-20261210-35); the privileged-use rule ({@link PrivilegedUse}) admits only SYSTEM,
     * Administrators or TrustedInstaller as owner of application code.
     */
    public static void ownTree(Path d) throws IOException {
        Launcher.run(List.of("icacls", d.toString(), "/setowner", "*S-1-5-32-544", "/T"));
    }

    /** The installer-shaped per-run root (created on first use). */
    public synchronized Path windowsRoot() throws IOException {
        if (windowsRoot == null) {
            Path parent = Path.of(System.getenv("ProgramData"), "GenealogyArchive");
            if (!Files.exists(parent)) {
                Files.createDirectory(parent);
                createdParent = parent;
                // sd-20261210-35: inheriting %ProgramData% expands CREATOR OWNER to the creating account (LA on hosted
                // runners). The installer-shaped parent gets the protected descriptor, services reading this folder only.
                descriptor(parent, "RX", "RX", false);
            }
            Path d = Files.createDirectory(parent.resolve("GateB-H-" + suffix));
            created.add(d);
            descriptor(d, "RX", "RX", false); // the installer's DataDir: both services read this directory only
            windowsRoot = d;
        }
        return windowsRoot;
    }

    /**
     * A directory under the root with its own complete descriptor ({@link #descriptor}, service entries inherited):
     * {@code webRights}/{@code workerRights} are F, M or RX, or null for none.
     */
    public Path windowsDirectory(String label, String webRights, String workerRights) throws IOException {
        Path d = Files.createDirectory(windowsRoot().resolve(label + "-" + (++windowsSeq)));
        descriptor(d, webRights, workerRights, true);
        return d;
    }

    /**
     * Windows application data for a scratch installation, in the accepted installer's shape: {@code staging} (both
     * services modify), {@code cache} (worker modify, web read), and the scratch managed volume {@code volume} (both
     * services modify; scratch volume). Returns the directory holding the three.
     */
    public Path windowsAppData() throws IOException {
        Path app = windowsDirectory("app", "RX", "RX");
        for (String[] c : new String[][] {{"staging", "M", "M"}, {"cache", "RX", "M"}, {"volume", "M", "M"}}) {
            descriptor(Files.createDirectory(app.resolve(c[0])), c[1], c[2], true);
        }
        return app;
    }

    public boolean windows() {
        return ProcessOracle.windows();
    }

    /** Linux: ensures the service user exists. Returns its name. */
    public String linuxServiceUser() throws IOException {
        try {
            Launcher.run(List.of("id", LINUX_SERVICE_USER));
        } catch (IOException absent) {
            Launcher.run(List.of("sudo", "-n", "useradd", "--system", "--no-create-home", "--shell", "/usr/sbin/nologin",
                    LINUX_SERVICE_USER));
        }
        return LINUX_SERVICE_USER;
    }

    /** A copy of the subject classes readable by every account used (never writable by them). */
    public Path subjectClasses(Path source) throws IOException {
        if (windows()) {
            Path d = windowsDirectory("subjects", "RX", "RX");
            copyTree(source, d);
            ownTree(d);
            return d;
        }
        Path d = Path.of("/opt/gateb-subjects-" + suffix);
        Launcher.run(List.of("sudo", "-n", "install", "-d", "-m", "0755", d.toString()));
        Launcher.run(List.of("sudo", "-n", "cp", "-r", source.toString() + "/.", d.toString()));
        Launcher.run(List.of("sudo", "-n", "chmod", "-R", "a+rX,go-w", d.toString()));
        created.add(d);
        return d;
    }

    /**
     * Proof 2 (f): the harness JVM's class path, copied (each directory and JAR) under one directory readable by every
     * account used (never writable by them). Returns the class path of the copies.
     */
    public String appClasspath() throws IOException {
        Path staging = Files.createTempDirectory("gateb-appcp");
        List<String> names = new ArrayList<>();
        int i = 0;
        for (String entry : System.getProperty("java.class.path").split(java.io.File.pathSeparator)) {
            Path src = Path.of(entry);
            if (!Files.exists(src)) {
                continue;
            }
            String n = String.format("%03d-%s", i++, src.getFileName());
            if (Files.isDirectory(src)) {
                copyTree(src, staging.resolve(n));
            } else {
                Files.copy(src, staging.resolve(n));
            }
            names.add(n);
        }
        Path d = subjectClasses(staging);
        StringBuilder cp = new StringBuilder();
        for (String n : names) {
            if (!cp.isEmpty()) {
                cp.append(java.io.File.pathSeparator);
            }
            cp.append(d.resolve(n));
        }
        return cp.toString();
    }

    /** A work directory every account used may write (subject records and commands only). */
    public Path workDirectory() throws IOException {
        if (windows()) {
            return windowsDirectory("work", "M", "M"); // subject records and commands: the two service identities only
        }
        Path d = Path.of("/tmp/gateb-work-" + suffix);
        Files.createDirectories(d);
        // Not sticky: subjects under other accounts must rename command files the harness created (sd-04 finding).
        Launcher.run(List.of("chmod", "0777", d.toString()));
        created.add(d);
        return d;
    }

    /**
     * The protected fence directory (plan §5.2 prerequisites): owned by root or Administrators, readable but not
     * writable by the service accounts.
     */
    public Path protectedDirectory(String label) throws IOException {
        if (windows()) {
            return windowsDirectory(label, "RX", "RX");
        }
        Path d = Path.of("/srv/gateb-" + label + "-" + suffix);
        Launcher.run(List.of("sudo", "-n", "install", "-d", "-o", "root", "-g", "root", "-m", "0755", d.toString()));
        created.add(d);
        return d;
    }

    /** Evidence for plan §5.2 "Invalid: directory permissions not as specified". Empty when as specified. */
    public Optional<String> permissionDefect(Path dir) throws IOException {
        if (windows()) {
            String acl = Launcher.run(List.of("icacls", dir.toString()));
            for (String line : acl.split("\\R")) {
                String l = line.toUpperCase(java.util.Locale.ROOT);
                boolean serviceOrUsers = l.contains("NT AUTHORITY\\SERVICE") || l.contains("BUILTIN\\USERS")
                        || l.contains("NT SERVICE\\");
                if (serviceOrUsers && (l.contains("(F)") || l.contains("(M)") || l.contains("(W)") || l.contains(",W")
                        || l.contains("(WD)") || l.contains("(AD)"))) {
                    return Optional.of("writable by a service principal: " + line.strip());
                }
            }
            return Optional.empty();
        }
        String owner = Launcher.run(List.of("stat", "-c", "%U:%G %a", dir.toString())).strip();
        String mode = owner.substring(owner.lastIndexOf(' ') + 1);
        int group = mode.charAt(mode.length() - 2) - '0';
        int other = mode.charAt(mode.length() - 1) - '0';
        if (!owner.startsWith("root:root ") || (group & 2) != 0 || (other & 2) != 0) {
            return Optional.of("owner/mode not as specified: " + owner);
        }
        try {
            Launcher.run(List.of("sudo", "-n", "-u", LINUX_SERVICE_USER, "test", "-w", dir.toString()));
            return Optional.of("writable by " + LINUX_SERVICE_USER);
        } catch (IOException notWritable) {
            return Optional.empty();
        }
    }

    public String describePermissions(Path dir) throws IOException {
        return windows() ? Launcher.run(List.of("icacls", dir.toString())).strip()
                : Launcher.run(List.of("stat", "-c", "%U:%G %a %n", dir.toString())).strip();
    }

    /** Administrative filesystem action inside a protected directory (root on Linux). */
    public void adminDelete(Path p) throws IOException {
        if (windows()) {
            Files.delete(p);
        } else {
            Launcher.run(List.of("sudo", "-n", "rm", "-f", p.toString()));
        }
    }

    public void adminCreateEmpty(Path p) throws IOException {
        if (windows()) {
            Files.createFile(p);
        } else {
            Launcher.run(List.of("sudo", "-n", "install", "-m", "0644", "/dev/null", p.toString()));
        }
    }

    /** Replaces {@code target} by a different object moved over it (rename). */
    public void adminReplace(Path target) throws IOException {
        Path other = target.resolveSibling(target.getFileName() + ".replacement");
        adminCreateEmpty(other);
        if (windows()) {
            Files.move(other, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } else {
            Launcher.run(List.of("sudo", "-n", "mv", "-f", other.toString(), target.toString()));
        }
    }

    /** A symbolic link (Linux) or directory junction (Windows) to {@code target}, created by the admin account. */
    public Path adminLink(Path link, Path target, boolean directory) throws IOException {
        if (windows()) {
            if (directory) {
                Launcher.run(List.of("cmd.exe", "/c", "mklink", "/J", link.toString(), target.toString()));
            } else {
                Files.createSymbolicLink(link, target);
            }
        } else {
            Launcher.run(List.of("sudo", "-n", "ln", "-s", target.toString(), link.toString()));
        }
        return link;
    }

    /** OS lock view of the fence object: {@code /proc/locks} lines for its inode, or pinned Handle output on Windows. */
    public String lockView(Path fence) {
        try {
            if (windows()) {
                String handle = System.getenv("GATEB_HANDLE");
                if (handle == null) {
                    return "Windows lock view unavailable: pinned Handle not provided (GATEB_HANDLE)";
                }
                return Launcher.run(List.of(handle, "-accepteula", "-nobanner", fence.toString())).strip();
            }
            String inode = Launcher.run(List.of("stat", "-c", "%i", fence.toString())).strip();
            StringBuilder b = new StringBuilder();
            for (String line : Files.readAllLines(Path.of("/proc/locks"))) {
                if (line.matches(".*:" + inode + " .*")) {
                    b.append(line.strip()).append(" | ");
                }
            }
            return "inode " + inode + ": " + (b.isEmpty() ? "no /proc/locks entry" : b.toString());
        } catch (IOException e) {
            return "lock view failed: " + e.getMessage();
        }
    }

    /** Removes the per-run directories (best effort; disposable host). */
    public void cleanup() {
        for (Path d : created.reversed()) {
            try {
                if (windows()) {
                    Launcher.run(List.of("cmd.exe", "/c", "rmdir", "/s", "/q", d.toString()));
                } else {
                    Launcher.run(List.of("sudo", "-n", "rm", "-rf", d.toString()));
                }
            } catch (IOException e) {
                System.err.println("cleanup of " + d + ": " + e.getMessage());
            }
        }
        if (createdParent != null) {
            try {
                Files.deleteIfExists(createdParent); // only if empty: another fixture's root may still be there
                createdParent = null;
            } catch (IOException e) {
                // not empty
            }
        }
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (var walk = Files.walk(from)) {
            for (Path p : walk.toList()) {
                Path t = to.resolve(from.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(t);
                } else {
                    Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
