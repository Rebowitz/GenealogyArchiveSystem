package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.installation.HostProtection.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C5: protected objects (contract s.5.3 Windows 1, s.6.3). */
class HostProtectionTest {

    private record Named(String getName) implements UserPrincipal {
        @Override
        public String getName() {
            return getName;
        }
    }

    private static final UserPrincipal SYSTEM = new Named("system");
    private static final UserPrincipal OTHER = new Named("other");
    private static final Path OBJECT = Path.of("object");

    @TempDir
    Path temp;

    @Test
    void c5_protection_aSystemFileIsProtectedAndAnOrdinaryOneIsNot() throws IOException {
        Path system = HostPlatform.current() == HostPlatform.WINDOWS
                ? Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toRealPath()
                : Path.of("/etc/passwd");
        assertThatCode(() -> HostProtection.requireChain(system, HostProtection.HOST)).doesNotThrowAnyException();
        Path ordinary = Files.createFile(temp.toRealPath().resolve("ordinary"));
        assertThatThrownBy(() -> HostProtection.requireChain(ordinary, HostProtection.HOST))
                .isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_protection_everyDirectoryAboveIsCheckedAndOnlyTheObjectMustBeUnwritable() throws Exception {
        Path object = Files.createFile(Files.createDirectories(temp.toRealPath().resolve("a/b")).resolve("object"));
        List<Path> replaceable = new ArrayList<>();
        List<Path> unwritable = new ArrayList<>();
        HostProtection.requireChain(object, (p, level) -> (level == Level.NOT_WRITABLE ? unwritable : replaceable).add(p));
        assertThat(unwritable).containsExactly(object);
        List<Path> above = new ArrayList<>();
        for (Path p = object.getParent(); p != null; p = p.getParent()) {
            above.add(p);
        }
        assertThat(replaceable).isEqualTo(above).endsWith(object.getRoot());
    }

    @Test
    void c5_protection_relativeMissingAndAliasedPathsAreRefused() throws IOException {
        Path dir = temp.toRealPath();
        Files.createFile(dir.resolve("object"));
        for (Path p : List.of(Path.of("object"), dir.resolve("missing"), dir.resolve("x/../object"))) {
            assertThatThrownBy(() -> HostProtection.requireChain(p, (o, l) -> { })).as(p.toString())
                    .isInstanceOf(NotEstablishedException.class);
        }
    }

    private static AclEntry allow(UserPrincipal who, Set<AclEntryFlag> flags, AclEntryPermission... rights) {
        return AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(who).setFlags(flags).setPermissions(rights).build();
    }

    private static void check(UserPrincipal owner, Level level, AclEntry... acl) throws NotEstablishedException {
        HostProtection.requireAuthoritiesOnly(OBJECT, owner, List.of(acl), Set.of(SYSTEM), level);
    }

    @Test
    void c5_protection_onlyAuthoritiesMayOwnOrChangeAnObject() throws Exception {
        AclEntry full = allow(SYSTEM, Set.of(), AclEntryPermission.values());
        AclEntry read = allow(OTHER, Set.of(), AclEntryPermission.READ_DATA, AclEntryPermission.EXECUTE);
        for (Level level : Level.values()) {
            check(SYSTEM, level, full, read, allow(OTHER, Set.of(AclEntryFlag.INHERIT_ONLY, AclEntryFlag.FILE_INHERIT),
                    AclEntryPermission.DELETE));
            assertThatThrownBy(() -> check(OTHER, level, full)).as("owner").isInstanceOf(NotEstablishedException.class);
            assertThatThrownBy(() -> check(SYSTEM, level)).as("no entries").isInstanceOf(NotEstablishedException.class);
            assertThatThrownBy(() -> check(SYSTEM, level, full, allow(OTHER, Set.of()))).as("rights not visible")
                    .isInstanceOf(NotEstablishedException.class);
            for (AclEntryPermission right : List.of(AclEntryPermission.DELETE, AclEntryPermission.DELETE_CHILD,
                    AclEntryPermission.WRITE_ACL, AclEntryPermission.WRITE_OWNER)) {
                assertThatThrownBy(() -> check(SYSTEM, level, full, read, allow(OTHER, Set.of(), right))).as(level + " " + right)
                        .isInstanceOf(NotEstablishedException.class);
            }
        }
        for (AclEntryPermission right : List.of(AclEntryPermission.WRITE_DATA, AclEntryPermission.APPEND_DATA,
                AclEntryPermission.WRITE_ATTRIBUTES, AclEntryPermission.WRITE_NAMED_ATTRS)) {
            check(SYSTEM, Level.NOT_REPLACEABLE, full, allow(OTHER, Set.of(), right));
            assertThatThrownBy(() -> check(SYSTEM, Level.NOT_WRITABLE, full, allow(OTHER, Set.of(), right))).as(right.name())
                    .isInstanceOf(NotEstablishedException.class);
        }
    }
}
