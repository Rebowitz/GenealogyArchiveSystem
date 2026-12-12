package org.genealogyarchive.platform;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D4-43 CP-01 (GAS-P4-026; feasibility branch). The installer's admission uses the services' principal model, not the
 * installing account's. A directory owned by the calling account (as a directory created by an individual administrator
 * is) is admitted by the calling process's own model, which trusts its own SID, but refused by
 * {@link WindowsTrustedChain#checkForServices} and {@link WindowsTrustedChain#checkExistingForServices}. A virtual
 * service account would refuse it too, because the creating account is not a principal it trusts. This is the property
 * the previous installer lacked: it could accept a tree the services then rejected. Real native observation (one
 * handle per observation) on the host's NTFS volume.
 */
@Tag("windows-host")
@EnabledOnOs(OS.WINDOWS)
class WindowsInstallerChainAdmissionTest {

    @TempDir
    Path temp;

    @Test
    void anAccountOwnedDirectoryIsRefusedUnderTheServicesModelEvenWhenItsCreatorWouldTrustIt() throws Exception {
        Path own = Files.createDirectory(temp.resolve("created-by-this-account"));
        String me = WindowsTrustedChain.ownSid().orElseThrow();
        // The condition is established, not assumed: the directory is owned by this individual account (an account may
        // always make itself owner). The process's default owner varies by host (Administrators on an elevated UAC
        // token; the account itself on the hosted runner image).
        UserPrincipal self = own.getFileSystem().getUserPrincipalLookupService()
                .lookupPrincipalByName(System.getProperty("user.name"));
        Files.setOwner(own, self);
        assertThat(Files.getOwner(own, LinkOption.NOFOLLOW_LINKS)).isEqualTo(self);

        WindowsTrustedChain.Check existing = WindowsTrustedChain.checkExistingForServices(own);
        String observed = existing.identities().get(own);
        assertThat(observed).as("the directory itself is observed").isNotNull();
        String sddl = observed.substring(observed.indexOf('|') + 1);
        // The premise in the observed descriptor: under the creating account's own resolution (which can read the
        // machine-relative alias LA when the account is the built-in Administrator, as on the hosted runner), the owner
        // field names that account.
        assertThat(WindowsTrustedChain.ownerSid(sddl, WindowsTrustedChain.machineAliases()))
                .as("owner of the observed descriptor %s", sddl).isEqualTo(me);
        // The services refuse the directory ITSELF (not only its ancestors), and the refusal is attributable to the
        // creating account: either its owner field is untrusted (an explicit account SID) or not even resolvable (the
        // LA alias, which a virtual service account cannot interpret), or an entry for the account is (LA).
        assertThat(existing.problems())
                .as("services-model problems of %s (descriptor %s)", own, sddl)
                .anySatisfy(p -> assertThat(p).satisfiesAnyOf(
                        q -> assertThat(q).startsWith(own + ": owner")
                                .containsAnyOf(me + " is not a trusted principal", "owner not established"),
                        q -> assertThat(q).isEqualTo(own + ": uninterpretable trustee 'LA'")));
        assertThat(existing.ok()).isFalse();
        assertThat(WindowsTrustedChain.checkForServices(own.resolve("staging")).ok()).isFalse();

        // The calling account's own model trusts its own SID: the owner of this directory is no problem there. This is
        // why an admission run by the installer under its own model could not detect the defect.
        assertThat(WindowsTrustedChain.check(own).problems())
                .noneSatisfy(p -> assertThat(p).contains(own + ": owner"));
    }

    @Test
    void existingModeObservesOnlyExistingComponents() {
        Path missing = temp.resolve("not-yet").resolve("deeper");
        WindowsTrustedChain.Check c = WindowsTrustedChain.checkExistingForServices(missing);
        assertThat(c.identities().keySet()).doesNotContain(missing, missing.getParent()).contains(temp);
    }

    @Test
    void applicationDirectoryTrustsNeitherTheCallingAccountNorItsEntriesOwners() throws Exception {
        // D4-44 CP-01 (D4-43-IR-01): application code is trusted to SYSTEM, Administrators and TrustedInstaller only. A
        // directory this account can modify, and a wrapper-named file inside it, are refused before any privileged use,
        // and each refused entry is named. The caller's own SID is not trusted, unlike the runtime staging model.
        Path app = Files.createDirectory(temp.resolve("application"));
        Path wrapper = Files.write(app.resolve("GenealogyArchive-Web.exe"), new byte[]{1, 2, 3});
        WindowsTrustedChain.Check check = WindowsTrustedChain.checkApplication(app);
        assertThat(check.ok()).isFalse();
        assertThat(check.problems()).as("problems %s", check.problems())
                .anySatisfy(p -> assertThat(p).startsWith(app.toString()));
        // The rule observes the existing entries only when the directory chain itself is admissible; a temp directory
        // never is, so the entry is not reached here (the hosted installer controls cover entry refusal).
        assertThat(Files.readAllBytes(wrapper)).containsExactly(1, 2, 3);
    }
}
