package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Test-only (Gate C increment C14): the host mechanisms for the development candidate. {@link #INSTALLED} is what an installation
 * has, with the product's own protection rule; {@link #FIXTURE} differs only in that rule, because a test cannot give a file to
 * root or SYSTEM, and is not in the candidate package. Neither qualifies a mechanism or a platform.
 */
public final class CandidateMechanisms {

    public static final CandidateMechanisms INSTALLED = new CandidateMechanisms(HostProtection.HOST);

    private final HostProtection.Rule rule;

    CandidateMechanisms(HostProtection.Rule rule) {
        this.rule = rule;
    }

    /** Takes the fence until this process ends. @return asks for its present problem */
    public Supplier<Optional<String>> hold(Path fence, InstallationFence.Mode mode) throws NotEstablishedException {
        return InstallationFence.hold(fence, mode, rule)::problem;
    }

    /** Only the host's administrators can change or replace the object. */
    public void requireProtected(Path object) throws NotEstablishedException {
        HostProtection.requireChain(object, rule);
    }

    /** Also, nobody else can read it: it holds secrets, or evidence that services have no part in. */
    public void requirePrivate(Path object) throws NotEstablishedException {
        requireProtected(object);
        if (rule != HostProtection.HOST) {
            return;
        }
        try {
            if (HostPlatform.current() == HostPlatform.LINUX) {
                Set<PosixFilePermission> p = Files.getPosixFilePermissions(object, LinkOption.NOFOLLOW_LINKS);
                if (p.contains(PosixFilePermission.GROUP_READ) || p.contains(PosixFilePermission.OTHERS_READ)) {
                    throw new NotEstablishedException(object + " can be read by others than root");
                }
                return;
            }
            var names = object.getFileSystem().getUserPrincipalLookupService();
            Set<Object> authorities = Set.of(names.lookupPrincipalByName("NT AUTHORITY\\SYSTEM"), names.lookupPrincipalByName("BUILTIN\\Administrators"));
            for (AclEntry e : Files.getFileAttributeView(object, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).getAcl()) {
                if (e.type() == AclEntryType.ALLOW && !authorities.contains(e.principal())) {
                    throw new NotEstablishedException(object + " is accessible to " + e.principal().getName());
                }
            }
        } catch (IOException e) {
            throw new NotEstablishedException("The protection of " + object + " could not be established", e);
        }
    }

    public String hostId() throws NotEstablishedException {
        return HostIdentifier.read();
    }

    public OwnProcess process() throws NotEstablishedException {
        return OwnProcess.capture();
    }
}
