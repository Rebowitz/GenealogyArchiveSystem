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
 * GitHub cells). Linux steps use {@code sudo -n}; Windows steps run as the (administrative) harness account and use
 * {@code icacls} with well-known SIDs: S-1-5-32-544 Administrators, S-1-5-18 SYSTEM, S-1-5-6 SERVICE (every service
 * process, including virtual service accounts), S-1-5-32-545 Users. Nothing here touches anything outside the
 * per-run directories it creates, except creating the Linux service user {@value #LINUX_SERVICE_USER} if absent
 * (the account the accepted systemd units use).
 */
public final class HostSetup {

    public static final String LINUX_SERVICE_USER = "genealogy-archive";

    private final String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    private final List<Path> created = new ArrayList<>();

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
            Path d = Path.of("C:\\gateb-subjects-" + suffix);
            copyTree(source, d);
            Launcher.run(List.of("icacls", d.toString(), "/grant", "*S-1-5-6:(OI)(CI)RX", "/grant", "*S-1-5-32-545:(OI)(CI)RX"));
            created.add(d);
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
            Path d = Files.createDirectories(Path.of("C:\\gateb-work-" + suffix));
            Launcher.run(List.of("icacls", d.toString(), "/grant", "*S-1-5-6:(OI)(CI)M", "/grant", "*S-1-5-32-545:(OI)(CI)M"));
            created.add(d);
            return d;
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
            Path d = Files.createDirectories(Path.of("C:\\gateb-" + label + "-" + suffix));
            Launcher.run(List.of("icacls", d.toString(), "/inheritance:r", "/grant:r", "*S-1-5-32-544:(OI)(CI)F",
                    "/grant:r", "*S-1-5-18:(OI)(CI)F", "/grant:r", "*S-1-5-6:(OI)(CI)RX", "/grant:r", "*S-1-5-32-545:(OI)(CI)RX"));
            created.add(d);
            return d;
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
