package org.genealogyarchive.platform.installation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C5: admission of the Windows helper and strict reading of its answer. The real helper is exercised on
 * Windows by {@link HostIdentifierTest} and {@link OwnProcessTest}.
 */
class WindowsNativeQueryTest {

    private static final String ROOT = "C:\\Windows";
    private static final String LIBRARY = "D:\\jdk\\bin;C:\\WINDOWS\\Sun\\Java\\bin;C:\\WINDOWS\\system32;C:\\WINDOWS;D:\\tools;.";
    private static final String SYSTEM = "C:\\Windows\\System32";

    @Test
    void c5_helper_theWindowsDirectoryMustBeTheOneTheJvmGotFromTheSystem() throws Exception {
        Map<String, String> env = Map.of("SystemRoot", ROOT, "windir", "C:\\WINDOWS");
        assertThat(WindowsNativeQuery.windowsDirectory(env, "amd64", LIBRARY)).isEqualTo(ROOT);
        assertThat(WindowsNativeQuery.windowsDirectory(Map.of("SYSTEMROOT", ROOT, "WINDIR", ROOT), "amd64", LIBRARY))
                .as("Windows environment names ignore case").isEqualTo(ROOT);
        for (String architecture : new String[] {"x86", "", "arm"}) {
            assertThatThrownBy(() -> WindowsNativeQuery.windowsDirectory(env, architecture, LIBRARY))
                    .isInstanceOf(NotEstablishedException.class);
        }
        for (String library : new String[] {"", "D:\\mylibs", LIBRARY.replace("C:\\WINDOWS;", "E:\\Windows;"),
                LIBRARY.replace("system32", "other")}) {
            assertThatThrownBy(() -> WindowsNativeQuery.windowsDirectory(env, "amd64", library)).as(library)
                    .isInstanceOf(NotEstablishedException.class);
        }
    }

    @ParameterizedTest
    @CsvSource({"C:\\Fake, C:\\Fake", "C:\\Windows, C:\\Other", "C:\\Windows,", ", C:\\Windows", "Windows, Windows",
            "\\\\server\\Windows, \\\\server\\Windows", "C:\\Windows\\..\\Fake, C:\\Windows\\..\\Fake"})
    void c5_helper_aContradictoryOrForeignEnvironmentIsRefused(String root, String windir) {
        Map<String, String> env = new HashMap<>();
        env.put("SystemRoot", root);
        env.put("windir", windir);
        assertThatThrownBy(() -> WindowsNativeQuery.windowsDirectory(env, "amd64", LIBRARY))
                .isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_helper_a32BitContextIsRefused() {
        Map<String, String> env = Map.of("SystemRoot", ROOT, "windir", ROOT, "PROCESSOR_ARCHITEW6432", "AMD64");
        assertThatThrownBy(() -> WindowsNativeQuery.windowsDirectory(env, "amd64", LIBRARY))
                .isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_helper_inheritsNothingThatCouldLoadCode() {
        Map<String, String> env = new HashMap<>(Map.of("PATH", "D:\\evil", "PSModulePath", "D:\\evil", "COR_PROFILER", "x",
                "COMPlus_Version", "x", "Temp", "D:\\temp"));
        WindowsNativeQuery.restrictEnvironment(env, ROOT);
        assertThat(env).containsOnlyKeys("SystemRoot", "windir", "SystemDrive", "PATH", "TEMP", "TMP")
                .containsEntry("PATH", SYSTEM + ";" + ROOT);
    }

    @Test
    void c5_helper_oneCompleteAnswerIsAccepted() throws Exception {
        assertThat(WindowsNativeQuery.parse("GAS-NATIVE/1|C:\\WINDOWS\\system32|4242|17|end", SYSTEM))
                .isEqualTo(new WindowsNativeQuery.Answer("4242", "17"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "GAS-NATIVE/1|C:\\Windows\\System32|4242|17", "GAS-NATIVE/1|C:\\Windows\\System32|4242|17|en",
            "GAS-NATIVE/2|C:\\Windows\\System32|4242|17|end", "noise GAS-NATIVE/1|C:\\Windows\\System32|4242|17|end",
            "GAS-NATIVE/1|C:\\Windows\\System32|4242|17|end\n", "GAS-NATIVE/1|C:\\Other\\System32|4242|17|end",
            "GAS-NATIVE/1|C:\\Windows\\System32|4242|17|18|end"})
    void c5_helper_partialUnexpectedOrForeignAnswersAreRefused(String output) {
        assertThatThrownBy(() -> WindowsNativeQuery.parse(output, SYSTEM)).isInstanceOf(NotEstablishedException.class);
    }
}
