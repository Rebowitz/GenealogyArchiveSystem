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
        assertThat(existing.problems())
                .as("the owning account is not trusted by the services (an LA-aliased owner is not even resolvable)")
                .anySatisfy(p -> assertThat(p).startsWith(own + ": owner")
                        .containsAnyOf(me + " is not a trusted principal", "owner not established"));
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
}
