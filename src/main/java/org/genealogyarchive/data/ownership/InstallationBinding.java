package org.genealogyarchive.data.ownership;

import java.util.Objects;

/**
 * The installation and designated host a writer claims to belong to (contract s.6.2, s.10.2), compared by T-1 with
 * {@code installation_state}. The values are supplied by the caller and only compared.
 *
 * <p>The product has <b>no source</b> of a binding: reading the configured installation ID and the OS machine
 * identifier (OD-8) is not implemented, no product code constructs this class ({@code ArchitectureTest}), and there is
 * no default or fallback value (D4-51D).
 */
public record InstallationBinding(String installationId, String hostId, ProcessIdentity.Platform hostPlatform) {

    public InstallationBinding {
        requireText(installationId, "installation ID");
        requireText(hostId, "host ID");
        Objects.requireNonNull(hostPlatform, "hostPlatform");
    }

    private static void requireText(String value, String what) {
        if (value == null || value.isBlank() || !value.equals(value.strip())) {
            throw new IllegalArgumentException("The " + what + " must be non-blank text without surrounding whitespace");
        }
    }
}
