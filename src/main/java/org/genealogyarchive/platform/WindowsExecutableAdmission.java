package org.genealogyarchive.platform;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * D4-42 FC-01/FC-03 (GAS-P4-008; FEASIBILITY BRANCH, pending independent verification). Admission of the OS Windows
 * PowerShell used by {@link WindowsSecurityHelper}, established by THIS JVM's own observations and never by anything
 * the helper reports. The Gate B harness keeps the same rule in {@code gateb.identity.WindowsExecutableAdmission}
 * (gateb compiles without the product by design).
 * <p>
 * <b>Trust bootstrap.</b> The environment ({@code SystemRoot}, {@code windir}) only PROPOSES a candidate. The
 * candidate is admitted when all of the following hold:
 * <ol>
 *   <li>The JVM is a native 64-bit process (amd64 or aarch64), not under WOW64. A 32-bit JVM's System32 accesses and
 *       child creation are redirected, so it is refused explicitly.</li>
 *   <li>Every component from the drive root to {@code powershell.exe} is an ordinary directory or file, observed with
 *       NOFOLLOW_LINKS. A symbolic link, junction or other reparse point is refused.</li>
 *   <li>The four anchors {@code %SystemRoot%}, {@code System32}, {@code WindowsPowerShell\v1.0} and
 *       {@code powershell.exe} are owned by {@code NT SERVICE\TrustedInstaller}. Ownership is read by the JDK's own
 *       native code and compared as a principal (by SID); the name is a service-account name and is not localized.
 *       Ordinary accounts cannot assign that owner. A look-alike root created by a caller is owned by the caller and is
 *       refused.</li>
 *   <li>After creation, the JVM reads the running child's actual image path through its own process object
 *       ({@code ProcessHandle.Info.command()}, which the OS reports for the process, not the helper). It must equal the
 *       admitted executable. The anchors' ownership and the executable's size and time stamps must be unchanged from
 *       pre-launch. The helper's self-reported image, when present, is corroboration only and must agree.</li>
 *   <li>The helper is a direct child of this JVM: no shell and no intermediate launcher. Its environment is constructed
 *       by {@link #environment} from an allowlist, so inherited profiler, runtime and module-path variables
 *       ({@code COR_*}, {@code COMPlus_*}, {@code DOTNET_*}, {@code PSModulePath} and others) cannot load code into it.</li>
 * </ol>
 * <b>Residual trust (stated, not hidden).</b> The integrity of the TrustedInstaller-owned OS system directory is a
 * trust root this JVM already shares: the JVM itself loads {@code kernel32.dll} and its other system libraries from
 * there. An administrator or TrustedInstaller who replaces System32 content is outside the supported model. The JDK
 * cannot attribute DACL entries to SIDs language-independently, and its ACL projection drops generic-rights bits, so
 * this admission does not re-derive the system directory's DACL. No debug or other privilege is enabled, and the
 * helper inherits the caller's token unchanged.
 */
public final class WindowsExecutableAdmission {

    public static final String TRUSTED_INSTALLER = "NT SERVICE\\TrustedInstaller";

    /** Environment variables passed to the helper (all others are dropped). */
    public static final List<String> PASSED = List.of("TEMP", "TMP", "USERPROFILE", "LOCALAPPDATA", "APPDATA", "USERNAME",
            "USERDOMAIN", "COMPUTERNAME", "PROCESSOR_ARCHITECTURE", "NUMBER_OF_PROCESSORS");

    /** An admitted executable with the observations that admitted it. */
    public record Admitted(Path executable, String systemRoot, Map<Path, String> anchors, String fingerprint) {
    }

    private WindowsExecutableAdmission() {
    }

    /** The syntactic candidate proposed by the environment, or null. */
    public static Path candidate(String root, String windir) {
        if (root == null || windir == null || !root.equalsIgnoreCase(windir) || !root.matches("(?i)[A-Z]:\\\\[^\\\\/:*?\"<>|]+")) {
            return null;
        }
        return Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
    }

    /** Pre-launch admission (see the class comment); throws with the exact refusal. */
    public static Admitted admit(String root, String windir, Map<String, String> env) throws IOException {
        Path exe = candidate(root, windir);
        if (exe == null) {
            throw new IOException("the system PowerShell is not established (SystemRoot/windir disagree, missing, or not an "
                    + "absolute local path)");
        }
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if (!arch.equals("amd64") && !arch.equals("aarch64")) {
            throw new IOException("the system PowerShell is not established for JVM architecture " + arch
                    + " (only a native 64-bit JVM is supported: a 32-bit JVM is redirected away from System32)");
        }
        if (env.get("PROCESSOR_ARCHITEW6432") != null) {
            throw new IOException("the system PowerShell is not established: this process runs under WOW64 (file-system redirection)");
        }
        Path cur = exe.getRoot();
        if (cur == null || !exe.isAbsolute()) {
            throw new IOException("the system PowerShell is not established: " + exe + " is not an absolute path on this platform");
        }
        if (!Files.isDirectory(cur, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("the system PowerShell is not established: " + cur + " is not a directory");
        }
        for (Path part : exe.getRoot().relativize(exe)) {
            cur = cur.resolve(part);
            boolean last = cur.equals(exe);
            BasicFileAttributes a;
            try {
                a = Files.readAttributes(cur, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (IOException e) {
                throw new IOException("the system PowerShell is not established: " + cur + " cannot be read (" + e + ")");
            }
            if (a.isSymbolicLink() || a.isOther() || (last ? !a.isRegularFile() : !a.isDirectory())) {
                throw new IOException("the system PowerShell is not established: " + cur
                        + " is a link, junction, other reparse point or the wrong type");
            }
        }
        Map<Path, String> anchors = anchors(root, exe);
        return new Admitted(exe, root, anchors, fingerprint(exe));
    }

    private static Map<Path, String> anchors(String root, Path exe) throws IOException {
        UserPrincipal ti;
        try {
            ti = FileSystems.getDefault().getUserPrincipalLookupService().lookupPrincipalByName(TRUSTED_INSTALLER);
        } catch (IOException | UnsupportedOperationException e) {
            throw new IOException("the system PowerShell is not established: " + TRUSTED_INSTALLER + " cannot be resolved (" + e + ")");
        }
        Map<Path, String> anchors = new LinkedHashMap<>();
        for (Path anchor : List.of(Path.of(root), Path.of(root, "System32"), exe.getParent(), exe)) {
            UserPrincipal owner = Files.getOwner(anchor, LinkOption.NOFOLLOW_LINKS);
            if (!owner.equals(ti)) {
                throw new IOException("the system PowerShell is not established: " + anchor + " is owned by " + owner.getName()
                        + ", not " + TRUSTED_INSTALLER);
            }
            anchors.put(anchor, owner.getName());
        }
        return anchors;
    }

    private static String fingerprint(Path exe) throws IOException {
        BasicFileAttributes a = Files.readAttributes(exe, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        return a.size() + "/" + a.creationTime().toMillis() + "/" + a.lastModifiedTime().toMillis();
    }

    /**
     * Post-creation admission of the running helper by this JVM's own observation (see the class comment): null when
     * admitted, else the refusal.
     */
    public static String running(Process p, Admitted a, String selfReported) {
        Optional<String> image;
        try {
            image = p.info().command();
        } catch (RuntimeException e) {
            image = Optional.empty();
        }
        if (image.isEmpty()) {
            return "the running helper's image cannot be observed by this JVM";
        }
        if (!image.get().equalsIgnoreCase(a.executable().toString())) {
            return "the running helper image " + image.get() + " is not the admitted " + a.executable();
        }
        if (selfReported != null && !selfReported.isEmpty() && !selfReported.strip().equalsIgnoreCase(image.get())) {
            return "the helper's self-reported image " + selfReported + " disagrees with the JVM's observation " + image.get();
        }
        try {
            if (!anchors(a.systemRoot(), a.executable()).equals(a.anchors())) {
                return "the executable's anchors changed between admission and use";
            }
            if (!fingerprint(a.executable()).equals(a.fingerprint())) {
                return "the executable changed between admission and use";
            }
        } catch (IOException e) {
            return e.getMessage();
        }
        return null;
    }

    /** The helper's environment: an allowlist built from {@code parent}, with the admitted system paths. */
    public static Map<String, String> environment(Admitted a, Map<String, String> parent) {
        Map<String, String> env = new LinkedHashMap<>();
        String root = a.systemRoot();
        env.put("SystemRoot", root);
        env.put("windir", root);
        env.put("SystemDrive", root.substring(0, 2));
        // Windows path text built from the admitted root (the admitted executable is exactly the candidate under it),
        // never from java.nio.file.Path, whose separator is the running platform's (D4-42 FC-01; ordinary CI on Linux).
        String psDir = root + "\\System32\\WindowsPowerShell\\v1.0";
        env.put("PATH", root + "\\System32;" + root + ";" + psDir);
        env.put("PSModulePath", psDir + "\\Modules");
        for (String k : PASSED) {
            for (var e : parent.entrySet()) {
                if (e.getKey().equalsIgnoreCase(k)) {
                    env.put(k, e.getValue());
                }
            }
        }
        return env;
    }

    /** For evidence: the admission outcome in this process. */
    public static String report() {
        try {
            Admitted a = admit(System.getenv("SystemRoot"), System.getenv("windir"), System.getenv());
            List<String> parts = new ArrayList<>();
            a.anchors().forEach((k, v) -> parts.add(k + " owner " + v));
            return "admitted " + a.executable() + " (" + String.join("; ", parts) + ")";
        } catch (IOException e) {
            return "NOT ESTABLISHED: " + e.getMessage();
        }
    }
}
