package org.genealogyarchive.data.ownership;

import org.genealogyarchive.identity.GlobalIds;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/**
 * One writer process, as it attributes itself in effect-owner tokens (contract s.5.1, s.5.4): its random instance ID,
 * the binding it was admitted under, its start time (attribution only) and its native identity, whose platform must be
 * the bound host's.
 *
 * @param startedAt kept to the microsecond, PostgreSQL's precision, so that a token always equals its stored form
 */
public record EffectOwner(InstallationBinding binding, UUID instance, Instant startedAt, ProcessIdentity identity) {

    public EffectOwner {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(identity, "identity");
        startedAt = Objects.requireNonNull(startedAt, "startedAt").truncatedTo(ChronoUnit.MICROS);
        if (identity.platform() != binding.hostPlatform()) {
            throw new IllegalArgumentException("A " + identity.platform() + " process identity does not belong to a "
                    + binding.hostPlatform() + " host");
        }
    }

    /** A complete token of this writer for one new interval. */
    OwnerToken newToken() {
        return new OwnerToken(instance, binding.hostId(), identity.pid(), startedAt, identity, GlobalIds.newId());
    }
}
