package io.casehub.neocortex.cognition.core;

import java.time.Instant;
import java.util.Objects;

/**
 * One agent's spent effort in a {@link CognitiveResourcePool}, as plain values.
 *
 * <p>The amount is stored with the instant it was last set. Recovery is applied on read from
 * the pool's clock, so a restored pool carries on recovering from where its clock then stands.
 *
 * @param amount effort spent and not yet recovered, as of {@code at}
 * @param at     when {@code amount} was set
 */
public record ResourcePoolSnapshot(double amount, Instant at) {
    public ResourcePoolSnapshot {
        Objects.requireNonNull(at, "at");
    }
}
