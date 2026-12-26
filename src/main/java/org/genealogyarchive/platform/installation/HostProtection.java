package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Whether a filesystem object is under the operating system's or the administrators' control (contract s.5.3 Windows 1,
 * s.6.3): owned by root, or by SYSTEM, Administrators or TrustedInstaller, and not changeable by anyone else.
 *
 * <p>Limits on Windows, all towards refusal except the last: the JDK resolves principals by name, so where these account
 * names are localized the check refuses; it shows an entry holding only generic rights as empty, which refuses; and it
 * does not show conditional or object entries at all, which only the object's trusted owner can add.
 */
final class HostProtection {

    /** What others must not be able to do. */
    enum Level {
        /** A directory on the way: others may add entries, but not delete, rename, take over or replace this one. */
        NOT_REPLACEABLE,
        /** Others may change nothing at all. */
        NOT_WRITABLE
    }

    /** Seam for tests, whose disposable objects cannot belong to root or SYSTEM. The product uses {@link #HOST} only. */
    @FunctionalInterface
    interface Rule {
        void require(Path object, Level level) throws IOException, NotEstablishedException;
    }

    static final Rule HOST = HostProtection::requireProtected;

    private static final Set<AclEntryPermission> REPLACE = EnumSet.of(AclEntryPermission.DELETE,
            AclEntryPermission.DELETE_CHILD, AclEntryPermission.WRITE_ACL, AclEntryPermission.WRITE_OWNER);
    private static final Set<AclEntryPermission> WRITE = EnumSet.of(AclEntryPermission.WRITE_DATA,
            AclEntryPermission.APPEND_DATA, AclEntryPermission.WRITE_ATTRIBUTES, AclEntryPermission.WRITE_NAMED_ATTRS);
    private static final List<String> WINDOWS_AUTHORITIES =
            List.of("NT SERVICE\\TrustedInstaller", "NT AUTHORITY\\SYSTEM", "BUILTIN\\Administrators");

    private HostProtection() {
    }

    /**
     * Requires {@code object} to be named by its canonical absolute path, every directory above it to be an ordinary,
     * protected directory, and the object itself to be unwritable by others.
     */
    static void requireChain(Path object, Rule rule) throws NotEstablishedException {
        try {
            if (!object.isAbsolute() || !object.toRealPath().toString().equals(object.toString())) {
                throw new NotEstablishedException(object + " is not a canonical absolute path (link, junction or alias)");
            }
            for (Path p = object; p != null; p = p.getParent()) {
                // The root cannot be replaced by a link; everything below it must be the ordinary object itself.
                if (p.getParent() != null && SafeFiles.isLinkOrReparsePoint(p)) {
                    throw new NotEstablishedException(p + " is a link or reparse point");
                }
                rule.require(p, p.equals(object) ? Level.NOT_WRITABLE : Level.NOT_REPLACEABLE);
            }
        } catch (IOException | RuntimeException e) {
            throw new NotEstablishedException("The protection of " + object + " could not be established", e);
        }
    }

    private static void requireProtected(Path object, Level level) throws IOException, NotEstablishedException {
        switch (HostPlatform.current()) {
            case LINUX -> requireRootOnly(object);
            case WINDOWS -> {
                AclFileAttributeView view =
                        Files.getFileAttributeView(object, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                if (view == null) {
                    throw new NotEstablishedException(object + " has no readable access control list");
                }
                requireAuthoritiesOnly(object, view.getOwner(), view.getAcl(), windowsAuthorities(), level);
            }
            default -> throw new NotEstablishedException("Unsupported host platform");
        }
    }

    /** Both levels are the same here: write permission on a directory is what allows replacing its entries. */
    private static void requireRootOnly(Path object) throws IOException, NotEstablishedException {
        Object uid = Files.getAttribute(object, "unix:uid", LinkOption.NOFOLLOW_LINKS);
        // An additional ACL entry with write access shows as group write permission.
        Set<PosixFilePermission> p = Files.getPosixFilePermissions(object, LinkOption.NOFOLLOW_LINKS);
        if (!Integer.valueOf(0).equals(uid)) {
            throw new NotEstablishedException(object + " is not owned by root");
        }
        if (p.contains(PosixFilePermission.GROUP_WRITE) || p.contains(PosixFilePermission.OTHERS_WRITE)) {
            throw new NotEstablishedException(object + " can be changed by accounts other than root");
        }
    }

    static void requireAuthoritiesOnly(Path object, UserPrincipal owner, List<AclEntry> acl, Set<UserPrincipal> authorities,
                                       Level level) throws NotEstablishedException {
        if (!authorities.contains(owner)) {
            throw new NotEstablishedException(object + " is owned by " + owner.getName());
        }
        if (acl.isEmpty()) {
            throw new NotEstablishedException(object + " has no visible access control entries");
        }
        for (AclEntry e : acl) {
            if (e.type() != AclEntryType.ALLOW || authorities.contains(e.principal())
                    || e.flags().contains(AclEntryFlag.INHERIT_ONLY)) {
                continue;
            }
            Set<AclEntryPermission> granted = e.permissions();
            boolean replace = granted.stream().anyMatch(REPLACE::contains);
            boolean write = granted.stream().anyMatch(WRITE::contains);
            if (granted.isEmpty() || replace || (write && level == Level.NOT_WRITABLE)) {
                throw new NotEstablishedException(object + " can be changed by " + e.principal().getName()
                        + " (or its rights are not visible)");
            }
        }
    }

    private static Set<UserPrincipal> windowsAuthorities() throws IOException {
        UserPrincipalLookupService names = FileSystems.getDefault().getUserPrincipalLookupService();
        Set<UserPrincipal> authorities = new HashSet<>();
        for (String name : WINDOWS_AUTHORITIES) {
            authorities.add(names.lookupPrincipalByName(name)); // compared by SID
        }
        return authorities;
    }
}
