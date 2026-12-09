package org.genealogyarchive.platform;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D4-41 CP-04 (GAS-P4-008; feasibility branch): the Windows trusted-chain rule on SDDL descriptors, independent of
 * the host (names are never used, so localized principal names cannot affect the result).
 */
class WindowsTrustedChainTest {

    private static final String OWN = "S-1-5-21-1-2-3-1001";
    private static final Set<String> TRUSTED = WindowsTrustedChain.trustedSids(OWN);
    private static final int REPLACE = WindowsTrustedChain.REPLACE;
    private static final int CREATE = WindowsTrustedChain.CREATE;
    private static final int WRITE_ANY = WindowsTrustedChain.WRITE_ANY;

    private static List<String> problems(String sddl, int dangerous) {
        return WindowsTrustedChain.daclProblems("X", WindowsTrustedChain.parse(sddl), TRUSTED, dangerous, true);
    }

    @Test
    void serviceSidsFollowTheWindowsDerivation() {
        assertThat(WindowsTrustedChain.serviceSid("TrustedInstaller")).isEqualTo(WindowsTrustedChain.TRUSTED_INSTALLER);
        // Read on a Windows host with "sc showsid GenealogyArchiveWeb".
        assertThat(WindowsTrustedChain.serviceSid("GenealogyArchiveWeb"))
                .isEqualTo("S-1-5-80-2314692071-1462330220-2129422796-3185563580-936055841");
        assertThat(TRUSTED).contains(WindowsTrustedChain.SYSTEM, WindowsTrustedChain.ADMINISTRATORS, OWN,
                WindowsTrustedChain.serviceSid("GenealogyArchiveWorker"));
    }

    @Test
    void theInstalledStagingDescriptorIsAccepted() {
        String web = WindowsTrustedChain.serviceSid("GenealogyArchiveWeb");
        String worker = WindowsTrustedChain.serviceSid("GenealogyArchiveWorker");
        String staging = "D:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICI;0x1301bf;;;" + web + ")(A;OICI;0x1301bf;;;" + worker + ")";
        assertThat(problems(staging, WRITE_ANY)).isEmpty();
    }

    @Test
    void programDataAllowsUsersToCreateButNotToReplace() {
        String programData = "D:PAI(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)(A;OICIIO;GA;;;CO)(A;OICI;0x1200a9;;;BU)(A;CI;DCLCRPCR;;;BU)";
        assertThat(problems(programData, REPLACE)).as("existing child: no replacement right for Users").isEmpty();
        assertThat(problems(programData, REPLACE | CREATE)).as("missing child: Users could plant it")
                .anyMatch(p -> p.contains("S-1-5-32-545") && p.contains("add-file"));
        assertThat(problems(programData, WRITE_ANY)).as("as the staging directory itself").isNotEmpty();
    }

    @Test
    void namedUsersGroupsAndAliasesAreUntrustedWhateverTheirName() {
        for (String trustee : List.of("S-1-5-21-1-2-3-1005", "BU", "AU", "WD", "IU", "S-1-5-21-9-9-9-513", "S-1-15-2-1", "OW")) {
            List<String> p = WindowsTrustedChain.daclProblems("X",
                    WindowsTrustedChain.parse("D:(A;;FA;;;SY)(A;;SD;;;" + trustee + ")"), TRUSTED, REPLACE, false);
            assertThat(p).as(trustee).anyMatch(x -> x.contains("delete"));
        }
    }

    @Test
    void inheritedDangerousRightsCountAndInheritOnlyEntriesDoNot() {
        assertThat(problems("D:AI(A;ID;0x40;;;BU)", REPLACE)).anyMatch(p -> p.contains("delete-child"));
        assertThat(problems("D:(A;OICIIO;FA;;;BU)", REPLACE)).isEmpty();
        assertThat(problems("D:(A;OICIID;DT;;;BU)", REPLACE)).anyMatch(p -> p.contains("delete-child"));
    }

    @Test
    void replacementRightsAndGenericRightsAreRecognised() {
        assertThat(problems("D:(A;;WD;;;BU)", REPLACE)).anyMatch(p -> p.contains("change-permissions"));
        assertThat(problems("D:(A;;WO;;;BU)", REPLACE)).anyMatch(p -> p.contains("take-ownership"));
        assertThat(problems("D:(A;;GA;;;BU)", REPLACE)).isNotEmpty();
        assertThat(problems("D:(A;;GW;;;BU)", REPLACE)).anyMatch(p -> p.contains("delete-child"));
        assertThat(problems("D:(A;;0x10000;;;BU)", REPLACE)).anyMatch(p -> p.contains("delete"));
        assertThat(problems("D:(A;;FR;;;BU)(A;;FX;;;WD)", REPLACE)).isEmpty();
    }

    @Test
    void denyEntriesOnlyRestrict() {
        assertThat(problems("D:(D;;FA;;;BU)(A;;FA;;;SY)", WRITE_ANY)).isEmpty();
    }

    @Test
    void uninterpretableDescriptorsFailClosed() {
        for (String bad : List.of("D:NO_ACCESS_CONTROL", "O:BAG:SY", "D:(OA;;FA;;bf967aba-0de6-11d0-a285-00aa003049e2;;BU)",
                "D:(XA;;FA;;;BU;(x))", "D:(A;;ZZ;;;BU)", "D:(A;;FA;;;Everyone)", "D:(A;XX;FA;;;BU)", "D:(A;;FA;;;BU)junk")) {
            assertThat(problems(bad, REPLACE)).as(bad).isNotEmpty();
        }
    }

    @Test
    void machineRelativeAliasesResolveOnlyWithTheMachineSid() {
        String sddl = "D:(A;OICI;FA;;;LA)";
        assertThat(problems(sddl, REPLACE)).as("unresolved LA").anyMatch(p -> p.contains("uninterpretable trustee 'LA'"));
        var resolved = WindowsTrustedChain.parse(sddl, java.util.Map.of("LA", "S-1-5-21-1-2-3-500"));
        assertThat(WindowsTrustedChain.daclProblems("X", resolved, WindowsTrustedChain.trustedSids("S-1-5-21-1-2-3-500"), REPLACE, true))
                .as("LA is the process's own account").isEmpty();
        assertThat(WindowsTrustedChain.daclProblems("X", resolved, TRUSTED, REPLACE, true)).as("LA is another account").isNotEmpty();
    }

    @Test
    void ownerRightsDependOnTheOwner() {
        String sddl = "D:(A;;WD;;;OW)";
        assertThat(WindowsTrustedChain.daclProblems("X", WindowsTrustedChain.parse(sddl), TRUSTED, REPLACE, true)).isEmpty();
        assertThat(WindowsTrustedChain.daclProblems("X", WindowsTrustedChain.parse(sddl), TRUSTED, REPLACE, false)).isNotEmpty();
    }

    @Test
    void anUnsupportedExecutableContextIsNotEstablished() {
        assertThat(WindowsTrustedChain.icacls(null, "C:\\Windows")).isNull();
        assertThat(WindowsTrustedChain.icacls("C:\\Windows", "D:\\Windows")).isNull();
        assertThat(WindowsTrustedChain.icacls("Windows", "Windows")).isNull();
        assertThat(WindowsTrustedChain.icacls("\\\\server\\share", "\\\\server\\share")).isNull();
    }
}
