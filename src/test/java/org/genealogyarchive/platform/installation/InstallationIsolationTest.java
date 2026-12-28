package org.genealogyarchive.platform.installation;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C5 (D4-51D): what these mechanisms offer from outside their package cannot be pointed at a substitute
 * source, and the product sources hold no synthetic identity. That nothing uses them is {@code ArchitectureTest}'s part.
 */
class InstallationIsolationTest {

    @Test
    void c5_isolation_noPublicEntryAcceptsASourceAnIdentityOrARule() {
        assertThat(publicStatics(HostIdentifier.class)).containsExactly("read()");
        assertThat(publicStatics(OwnProcess.class)).containsExactly("capture()");
        assertThat(publicStatics(InstallationFence.class)).containsExactly("hold(Path,Mode)");
        assertThat(publicStatics(FormerProcess.class)).as("the recorded identity and host are data, not sources").containsExactly("observe(String,String)");
        assertThat(InstallationFence.class.getConstructors()).isEmpty();
        for (Class<?> internal : List.of(HostProtection.class, HostProtection.Rule.class, LinuxOwnProcess.class,
                LinuxOwnProcess.Procfs.class, FormerProcess.HostId.class, WindowsNativeQuery.class)) {
            assertThat(Modifier.isPublic(internal.getModifiers())).as(internal.getName()).isFalse();
        }
    }

    @Test
    void c5_isolation_theFenceOffersNoRelease() {
        assertThat(AutoCloseable.class.isAssignableFrom(InstallationFence.class)).isFalse();
        assertThat(Arrays.stream(InstallationFence.class.getMethods()).filter(m -> m.getDeclaringClass() == InstallationFence.class)
                .map(Method::getName)).containsExactlyInAnyOrder("hold", "mode", "problem");
    }

    @Test
    void c5_isolation_theProductHoldsNoSyntheticIdentityAndNoSettingForThese() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main"))) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                String text = Files.readString(f, StandardCharsets.ISO_8859_1);
                assertThat(text).as(f.toString()).doesNotContain("synthetic-", "archive.expectedId", "installation.id");
            }
        }
        assertThat(Files.readString(Path.of("config/installation.example.yml"))).doesNotContain("expectedId", "fence");
    }

    private static List<String> publicStatics(Class<?> c) {
        return Arrays.stream(c.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()))
                .map(m -> m.getName() + "(" + String.join(",", Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).toList()) + ")")
                .toList();
    }
}
