package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.ProcessIdentity.InvalidProcessIdentity;
import org.genealogyarchive.data.ownership.ProcessIdentity.Platform;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C4, control 14: strict process identities and complete, consistent tokens (contract s.5.3, s.5.4). */
class OwnershipValuesTest {

    private static final String LINUX = "gas-pid/1;linux;boot=0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0;pid=4242;ticks=987654321";
    private static final String WINDOWS = "gas-pid/1;windows;pid=4242;created=134112345678901234";
    private static final Instant START = Instant.parse("2026-12-25T10:11:12.123456Z");

    @Test
    void c4_14_canonicalIdentitiesAreAcceptedUnchanged() {
        ProcessIdentity linux = ProcessIdentity.parse(LINUX);
        assertThat(linux.platform()).isEqualTo(Platform.LINUX);
        assertThat(linux.pid()).isEqualTo(4242);
        assertThat(linux).hasToString(LINUX).isEqualTo(ProcessIdentity.parse(LINUX));
        ProcessIdentity windows = ProcessIdentity.parse(WINDOWS);
        assertThat(windows.platform()).isEqualTo(Platform.WINDOWS);
        assertThat(windows.pid()).isEqualTo(4242);
        assertThat(windows).hasToString(WINDOWS).isNotEqualTo(linux);
        assertThat(ProcessIdentity.parse("gas-pid/1;windows;pid=4294967295;created=1").pid()).isEqualTo(4294967295L);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "", " ", "4242",
            // other version, platform or letter case
            "gas-pid/2;windows;pid=4242;created=1", "gas-pid/1;macos;pid=4242;created=1", "GAS-PID/1;windows;pid=1;created=1",
            // missing, additional, reordered or mixed fields
            "gas-pid/1;windows;pid=4242", "gas-pid/1;windows;pid=4242;created=1;x=1", "gas-pid/1;windows;created=1;pid=4242",
            "gas-pid/1;windows;pid=4242;ticks=1", "gas-pid/1;linux;pid=4242;ticks=1",
            "gas-pid/1;linux;boot=0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0;pid=4242;created=1",
            // non-canonical text
            "gas-pid/1;windows;pid=04242;created=1", "gas-pid/1;windows;pid=+4242;created=1", " gas-pid/1;windows;pid=4242;created=1",
            "gas-pid/1;windows;pid=4242;created=1\n", "gas-pid/1;windows;pid=4242;created=",
            "gas-pid/1;windows;pid=\u0664\u0662;created=1",
            "gas-pid/1;linux;boot=0F1E2D3C-4B5A-6978-8796-A5B4C3D2E1F0;pid=4242;ticks=1",
            "gas-pid/1;linux;boot=0f1e2d3c4b5a69788796a5b4c3d2e1f0;pid=4242;ticks=1",
            // out of range
            "gas-pid/1;windows;pid=0;created=1", "gas-pid/1;windows;pid=4294967296;created=1", "gas-pid/1;windows;pid=4242;created=0",
            "gas-pid/1;windows;pid=4242;created=9223372036854775808", "gas-pid/1;windows;pid=4242;created=99999999999999999999",
            "gas-pid/1;linux;boot=0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0;pid=2147483648;ticks=1"})
    void c4_14_legacyMalformedOrUnsupportedIdentitiesAreRefused(String text) {
        assertThatThrownBy(() -> ProcessIdentity.parse(text)).isInstanceOf(InvalidProcessIdentity.class);
    }

    @Test
    void c4_14_aTokenIsCompleteAndAgreesWithItsIdentity() {
        ProcessIdentity id = ProcessIdentity.parse(WINDOWS);
        UUID a = UUID.randomUUID();
        assertThatThrownBy(() -> new OwnerToken(a, "host", 4243, START, id, a)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OwnerToken(a, "host", 4242, START.plusNanos(1), id, a))
                .as("would not equal its stored form").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OwnerToken(null, "host", 4242, START, id, a)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OwnerToken(a, null, 4242, START, id, a)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OwnerToken(a, "host", 4242, null, id, a)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OwnerToken(a, "host", 4242, START, null, a)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OwnerToken(a, "host", 4242, START, id, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void c4_14_anOwnersIdentityMustBelongToItsBoundHost() {
        InstallationBinding linuxHost = new InstallationBinding("test-installation", "test-host", Platform.LINUX);
        InstallationBinding windowsHost = new InstallationBinding("test-installation", "test-host", Platform.WINDOWS);
        assertThatThrownBy(() -> new EffectOwner(linuxHost, UUID.randomUUID(), START, ProcessIdentity.parse(WINDOWS)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EffectOwner(windowsHost, UUID.randomUUID(), START, ProcessIdentity.parse(LINUX)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InstallationBinding("test-installation", " ", Platform.LINUX))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InstallationBinding(null, "test-host", Platform.LINUX))
                .isInstanceOf(IllegalArgumentException.class);

        EffectOwner owner = new EffectOwner(windowsHost, UUID.randomUUID(), START.plusNanos(789), ProcessIdentity.parse(WINDOWS));
        OwnerToken first = owner.newToken();
        assertThat(first).isEqualTo(new OwnerToken(owner.instance(), "test-host", 4242, START, owner.identity(), first.interval()));
        assertThat(owner.newToken().interval()).as("unique per interval").isNotEqualTo(first.interval());
    }
}
