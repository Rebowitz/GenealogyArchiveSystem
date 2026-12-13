package org.genealogyarchive.platform;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D4-45 CP-01 (D4-43-IR-01; feasibility branch): the pure application/data directory separation rule, independent of
 * the host. The native path resolution and file-identity comparison run in the hosted Windows installer controls
 * (scripts/ci/service-test-windows.ps1).
 */
class WindowsInstallerSeparationTest {

    private static final String APP = "C:\\Program Files\\GenealogyArchive";
    private static final String DATA = "C:\\ProgramData\\GenealogyArchive";

    @Test
    void disjointDirectoriesAreAccepted() {
        assertThat(WindowsTrustedChain.separationProblems(APP, DATA)).isEmpty();
        // A shared name prefix is not containment (separator-aware).
        assertThat(WindowsTrustedChain.separationProblems("C:\\Gas\\App", "C:\\Gas\\AppData")).isEmpty();
        assertThat(WindowsTrustedChain.separationProblems("C:\\Gas\\AppData", "C:\\Gas\\App")).isEmpty();
    }

    @Test
    void equalDirectoriesAreRefusedWhateverTheCaseOrTrailingSeparator() {
        assertThat(WindowsTrustedChain.separationProblems(DATA, DATA)).singleElement().asString().contains("same directory");
        assertThat(WindowsTrustedChain.separationProblems("C:\\PROGRAMDATA\\genealogyarchive\\", DATA)).singleElement().asString()
                .contains("same directory");
    }

    @Test
    void appDirInsideDataDirIsRefusedIncludingWritableDataChildren() {
        assertThat(WindowsTrustedChain.separationProblems(DATA + "\\App", DATA)).singleElement().asString().contains("lies inside DataDir");
        assertThat(WindowsTrustedChain.separationProblems(DATA + "\\logs\\App", DATA)).singleElement().asString().contains("lies inside DataDir");
        assertThat(WindowsTrustedChain.separationProblems("c:\\programdata\\GENEALOGYARCHIVE\\Logs\\service\\App", DATA)).singleElement()
                .asString().contains("lies inside DataDir");
    }

    @Test
    void dataDirInsideAppDirIsRefused() {
        assertThat(WindowsTrustedChain.separationProblems(APP, APP + "\\Data")).singleElement().asString().contains("DataDir")
                .contains("lies inside AppDir");
    }

    @Test
    void onlyPlainAbsoluteDriveLetterPathsAreSupported() {
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", APP)).isNull();
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", APP + "\\")).isNull();
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "\\\\server\\share\\App")).contains("UNC");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "\\\\?\\C:\\App")).contains("UNC");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "\\\\.\\C:\\App")).contains("UNC");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "C:/ProgramData/GenealogyArchive")).contains("'/'");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "App")).contains("not an absolute");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "C:App")).contains("not an absolute");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "C:\\")).contains("volume root");
        // Windows strips a trailing dot or space: "GenealogyArchive." names the DataDir itself.
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", DATA + ".")).contains("dot or space");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", DATA + " \\App")).contains("dot or space");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", DATA + "\\..\\GenealogyArchive")).contains("relative component");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", DATA + "\\App::$DATA")).contains("stream");
        assertThat(WindowsTrustedChain.pathSyntaxProblem("AppDir", "C:\\Gas\\\\App")).contains("empty path component");
    }
}
