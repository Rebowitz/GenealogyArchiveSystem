package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.installation.WindowsNativeQuery.Answer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C5, OD-8: the machine identifier is read from its one source, or not established. */
class HostIdentifierTest {

    private static final String LINUX = "0123456789abcdef0123456789abcdef";
    private static final String GUID = "01234567-89ab-cdef-0123-456789abcdef";
    private static final HostProtection.Rule FIXTURE = (object, level) -> { };

    @TempDir
    Path temp;

    /** The real source of the machine running the tests. The value is neither shown nor kept. */
    @Test
    void c5_host_thisHostHasOneStableReadableIdentifier() throws Exception {
        String first = HostIdentifier.read();
        assertThat(first.matches("[0-9a-f]{32}|[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")).isTrue();
        assertThat(HostIdentifier.read().equals(first)).as("same value again").isTrue();
    }

    @Test
    void c5_host_canonicalValuesAreAccepted() throws Exception {
        assertThat(HostIdentifier.fromLinux(LINUX + "\n")).isEqualTo(LINUX);
        assertThat(HostIdentifier.fromLinux(LINUX)).isEqualTo(LINUX);
        assertThat(HostIdentifier.fromWindows(new Answer("MachineGuid", GUID))).isEqualTo(GUID);
        assertThat(HostIdentifier.fromWindows(new Answer("MachineGuid", GUID.toUpperCase()))).isEqualTo(GUID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "uninitialized\n", "00000000000000000000000000000000\n",
            "0123456789ABCDEF0123456789ABCDEF\n", "0123456789abcdef0123456789abcde\n", "0123456789abcdef0123456789abcdef0\n",
            "0123456789abcdef0123456789abcdef\n\n", "0123456789abcdef0123456789abcdef\r\n", " 0123456789abcdef0123456789abcdef",
            GUID + "\n"})
    void c5_host_anythingElseOnLinuxIsNotEstablished(String content) {
        assertThatThrownBy(() -> HostIdentifier.fromLinux(content)).isInstanceOf(NotEstablishedException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "00000000-0000-0000-0000-000000000000", LINUX, "{" + GUID + "}", GUID + " ", GUID + "0"})
    void c5_host_anythingElseOnWindowsIsNotEstablished(String value) {
        assertThatThrownBy(() -> HostIdentifier.fromWindows(new Answer("MachineGuid", value)))
                .isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_host_anAnswerAboutSomethingElseIsNotEstablished() {
        assertThatThrownBy(() -> HostIdentifier.fromWindows(new Answer("4242", GUID))).isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_host_aMissingOverlongOrNonFileSourceIsNotEstablished() throws IOException, NotEstablishedException {
        Path dir = temp.toRealPath();
        Path good = Files.writeString(dir.resolve("good"), LINUX + "\n");
        assertThat(HostIdentifier.readLinux(good, FIXTURE)).as("positive control").isEqualTo(LINUX);
        Path overlong = Files.writeString(dir.resolve("overlong"), LINUX + "\n" + "x".repeat(1000));
        for (Path source : new Path[] {dir.resolve("missing"), overlong, dir}) {
            assertThatThrownBy(() -> HostIdentifier.readLinux(source, FIXTURE)).as(source.toString())
                    .isInstanceOf(NotEstablishedException.class);
        }
    }

    /** A well-formed file that ordinary accounts can change is no operating system identifier. */
    @Test
    void c5_host_anUnprotectedSourceIsNotEstablished() throws IOException {
        Path forged = Files.writeString(temp.toRealPath().resolve("machine-id"), LINUX + "\n");
        assertThatThrownBy(() -> HostIdentifier.readLinux(forged, HostProtection.HOST)).isInstanceOf(NotEstablishedException.class);
    }

    @Test
    void c5_host_noRefusalRepeatsTheValue() {
        assertThatThrownBy(() -> HostIdentifier.fromLinux(LINUX.toUpperCase())).hasMessageNotContaining(LINUX.toUpperCase());
    }
}
