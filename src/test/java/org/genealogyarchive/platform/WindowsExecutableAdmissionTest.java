package org.genealogyarchive.platform;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * D4-42 FC-01 (GB-IR-01/PREP-009; GAS-P4-008; feasibility branch): the JVM-side admission of the OS PowerShell used
 * as the native security helper. The Windows cases are REAL controls on the host's filesystem and processes: a
 * look-alike root that an ordinary account created (holding genuine PowerShell bytes), a junction to the real
 * System32, and a running image that is not the admitted executable. None of them may establish trust, whatever the
 * candidate executable would report about itself.
 */
class WindowsExecutableAdmissionTest {

    private static final String ROOT = System.getenv("SystemRoot");

    @Test
    void theEnvironmentOnlyProposesASyntacticCandidate() {
        assertThat(WindowsExecutableAdmission.candidate(null, "C:\\Windows")).isNull();
        assertThat(WindowsExecutableAdmission.candidate("C:\\Windows", "D:\\Windows")).isNull();
        assertThat(WindowsExecutableAdmission.candidate("Windows", "Windows")).isNull();
        assertThat(WindowsExecutableAdmission.candidate("\\\\server\\share", "\\\\server\\share")).isNull();
        assertThat(WindowsExecutableAdmission.candidate("C:\\Windows", "c:\\windows"))
                .isEqualTo(Path.of("C:\\Windows", "System32", "WindowsPowerShell", "v1.0", "powershell.exe"));
    }

    @Test
    void theHelperEnvironmentIsAnAllowlistThatDropsCodeLoadingVariables() {
        var admitted = new WindowsExecutableAdmission.Admitted(
                Path.of("C:\\Windows", "System32", "WindowsPowerShell", "v1.0", "powershell.exe"), "C:\\Windows", Map.of(), "f");
        Map<String, String> parent = new HashMap<>();
        parent.put("COR_ENABLE_PROFILING", "1");
        parent.put("COR_PROFILER_PATH", "C:\\evil\\p.dll");
        parent.put("COMPlus_ETWEnabled", "0");
        parent.put("DOTNET_STARTUP_HOOKS", "C:\\evil\\h.dll");
        parent.put("PSModulePath", "C:\\Users\\x\\Documents\\WindowsPowerShell\\Modules");
        parent.put("PATH", "C:\\evil;C:\\Windows\\System32");
        parent.put("SystemRoot", "C:\\Lookalike");
        parent.put("Temp", "C:\\Users\\x\\AppData\\Local\\Temp");
        Map<String, String> env = WindowsExecutableAdmission.environment(admitted, parent);
        assertThat(env).doesNotContainKeys("COR_ENABLE_PROFILING", "COR_PROFILER_PATH", "COMPlus_ETWEnabled", "DOTNET_STARTUP_HOOKS");
        assertThat(env).containsEntry("SystemRoot", "C:\\Windows").containsEntry("windir", "C:\\Windows")
                .containsEntry("PSModulePath", "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\Modules")
                .containsEntry("PATH", "C:\\Windows\\System32;C:\\Windows;C:\\Windows\\System32\\WindowsPowerShell\\v1.0")
                .containsEntry("TEMP", "C:\\Users\\x\\AppData\\Local\\Temp");
    }

    @Test
    @Tag("windows-host")
    @EnabledOnOs(OS.WINDOWS)
    void theRealSystemPowerShellIsAdmittedByTheJvmsOwnObservations() throws IOException {
        var a = WindowsExecutableAdmission.admit(ROOT, System.getenv("windir"), System.getenv());
        assertThat(a.anchors()).hasSize(4).allSatisfy((p, owner) -> assertThat(owner).isEqualToIgnoringCase("NT SERVICE\\TrustedInstaller"));
    }

    @Test
    @Tag("windows-host")
    @EnabledOnOs(OS.WINDOWS)
    void aLookAlikeRootCreatedByAnOrdinaryAccountIsRefusedEvenWithGenuineBytes() throws IOException {
        // A drive-root folder, as SystemRoot is: ordinary accounts may create these (Authenticated Users: add-subdirectory).
        Path fake = Files.createDirectory(driveRoot().resolve("GasLookalike-" + java.util.UUID.randomUUID()));
        try {
            Path v1 = Files.createDirectories(fake.resolve("System32").resolve("WindowsPowerShell").resolve("v1.0"));
            Files.copy(Path.of(ROOT, "System32", "WindowsPowerShell", "v1.0", "powershell.exe"), v1.resolve("powershell.exe"));
            assertThatThrownBy(() -> WindowsExecutableAdmission.admit(fake.toString(), fake.toString(), Map.of()))
                    .isInstanceOf(IOException.class).hasMessageContaining("is owned by")
                    .hasMessageContaining("not NT SERVICE\\TrustedInstaller");
        } finally {
            deleteTree(fake);
        }
    }

    private static Path driveRoot() {
        return Path.of(ROOT).getRoot();
    }

    private static void deleteTree(Path p) throws IOException {
        try (var s = Files.walk(p)) {
            for (Path q : s.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(q);
            }
        }
    }

    @Test
    @Tag("windows-host")
    @EnabledOnOs(OS.WINDOWS)
    void aJunctionToTheRealSystemDirectoryIsRefused() throws Exception {
        Path fake = Files.createDirectory(driveRoot().resolve("GasJunction-" + java.util.UUID.randomUUID()));
        Process mk = new ProcessBuilder(Path.of(ROOT, "System32", "cmd.exe").toString(), "/c", "mklink", "/J",
                fake.resolve("System32").toString(), Path.of(ROOT, "System32").toString()).redirectErrorStream(true).start();
        mk.getInputStream().readAllBytes();
        assertThat(mk.waitFor(30, TimeUnit.SECONDS)).isTrue();
        assertThat(Files.isDirectory(fake.resolve("System32").resolve("WindowsPowerShell"))).as("junction created").isTrue();
        try {
            assertThatThrownBy(() -> WindowsExecutableAdmission.admit(fake.toString(), fake.toString(), Map.of()))
                    .isInstanceOf(IOException.class).hasMessageContaining("reparse point");
        } finally {
            Files.deleteIfExists(fake.resolve("System32")); // removes the junction itself, never its target
            Files.deleteIfExists(fake);
        }
    }

    @Test
    @Tag("windows-host")
    @EnabledOnOs(OS.WINDOWS)
    void aRunningImageThatIsNotTheAdmittedExecutableIsRefusedWhateverItReports() throws Exception {
        var a = WindowsExecutableAdmission.admit(ROOT, System.getenv("windir"), System.getenv());
        Process other = new ProcessBuilder(Path.of(ROOT, "System32", "cmd.exe").toString(), "/c", "ping", "-n", "5", "127.0.0.1")
                .redirectErrorStream(true).start();
        try {
            // The self-report claims the admitted path; the JVM's own observation of the child is what counts.
            assertThat(WindowsExecutableAdmission.running(other, a, a.executable().toString()))
                    .contains("is not the admitted");
        } finally {
            other.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        }
    }

    @Test
    @Tag("windows-host")
    @EnabledOnOs(OS.WINDOWS)
    void theGenuineHelperIsAdmittedAndASelfReportThatDisagreesIsRefused() throws Exception {
        var a = WindowsExecutableAdmission.admit(ROOT, System.getenv("windir"), System.getenv());
        Process ps = new ProcessBuilder(a.executable().toString(), "-NoProfile", "-NonInteractive", "-Command",
                "[System.Threading.Thread]::Sleep(5000)").redirectErrorStream(true).start();
        try {
            assertThat(WindowsExecutableAdmission.running(ps, a, null)).isNull();
            assertThat(WindowsExecutableAdmission.running(ps, a, "C:\\Lookalike\\powershell.exe")).contains("disagrees");
        } finally {
            ps.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        }
    }
}
