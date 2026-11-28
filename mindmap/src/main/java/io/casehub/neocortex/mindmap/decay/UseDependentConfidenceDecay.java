package io.casehub.neocortex.mindmap.decay;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.mindmap.NodeActivity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Use-dependent forgetting for MindMap confidence.
 *
 * <p>{@code value(t) = stored × 2^(−Δt / h)}, where
 * <ul>
 *   <li>{@code Δt} is the time since the node was last <em>used</em>: the latest of its
 *       {@link Confidence#decayReference()} and its re-observation, retrieval and progress
 *       timestamps ({@link NodeActivity#lastActivity}). Forgetting runs from the last use,
 *       not from creation (Ebbinghaus 1885 savings; Bjork &amp; Bjork 1992: retrieval resets
 *       retrieval strength). The stored value is never overwritten by decay, so a re-use
 *       restores it.</li>
 *   <li>{@code h = base × originFactor × (1 + ln(1 + s))}, with {@code s} the storage
 *       strength (re-observations plus retrievals, {@link NodeActivity#storageStrength}).
 *       More practice gives slower forgetting (Bjork &amp; Bjork 1992; the logarithmic
 *       growth echoes ACT-R base-level learning, Anderson &amp; Schooler 1991, where
 *       activation grows with the log of the number of uses). The {@code ln(1 + s)} form is
 *       the one {@code RetrievalStrength} already used; it is a design heuristic, not a
 *       fitted model.</li>
 *   <li>{@code originFactor} makes what was stated outright last longer than what was
 *       inferred, and inferences longer than speculation. The default factors
 *       (STATED 4, INFERRED 1, SPECULATED 0.5, UNKNOWN 1) are design heuristics.</li>
 * </ul>
 *
 * <p>Exponential decay with a half-life is itself a simplification: empirical forgetting is
 * closer to a power law (Wixted &amp; Ebbesen 1991). It is kept because edge types already
 * declare half-lives.
 */
public final class UseDependentConfidenceDecay {

    private final double baseHalfLifeDays;
    private final double statedFactor;
    private final double inferredFactor;
    private final double speculatedFactor;
    private final double unknownFactor;
    private final Clock clock;

    public UseDependentConfidenceDecay(double baseHalfLifeDays, double statedFactor, double inferredFactor,
                                       double speculatedFactor, double unknownFactor, Clock clock) {
        if (baseHalfLifeDays <= 0) {throw new IllegalArgumentException("half-life must be > 0");}
        this.baseHalfLifeDays = baseHalfLifeDays;
        this.statedFactor = statedFactor;
        this.inferredFactor = inferredFactor;
        this.speculatedFactor = speculatedFactor;
        this.unknownFactor = unknownFactor;
        this.clock = clock;
    }

    /** Default origin factors with the given base half-life. */
    public static UseDependentConfidenceDecay withDefaults(double baseHalfLifeDays, Clock clock) {
        return new UseDependentConfidenceDecay(baseHalfLifeDays, 4.0, 1.0, 0.5, 1.0, clock);
    }

    public double baseHalfLifeDays() {return baseHalfLifeDays;}

    public Clock clock() {return clock;}

    /** Decayed value for a node or edge with the given properties, using the base half-life. */
    public double decay(Confidence confidence, Map<String, String> properties) {
        return decay(confidence, properties, baseHalfLifeDays);
    }

    /**
     * Decayed value with an explicit base half-life (an edge type's declared half-life).
     * Returns the stored value unchanged when there is no reference time.
     */
    public double decay(Confidence confidence, Map<String, String> properties, double halfLifeDays) {
        if (confidence == null) {return 1.0;}
        Instant reference = latest(confidence.decayReference(),
                                   properties != null ? NodeActivity.lastActivity(properties) : null);
        if (reference == null) {return confidence.value();}
        double hours = Duration.between(reference, clock.instant()).toMinutes() / 60.0;
        if (hours <= 0) {return confidence.value();}
        int strength = properties != null ? NodeActivity.storageStrength(properties) : 0;
        double halfLifeHours = halfLifeDays * 24.0 * originFactor(confidence.origin())
                               * (1.0 + Math.log1p(strength));
        return confidence.value() * Math.pow(2.0, -hours / halfLifeHours);
    }

    double originFactor(ConfidenceOrigin origin) {
        if (origin == null) {return unknownFactor;}
        return switch (origin) {
            case STATED -> statedFactor;
            case INFERRED -> inferredFactor;
            case SPECULATED -> speculatedFactor;
            case UNKNOWN -> unknownFactor;
        };
    }

    private static Instant latest(Instant a, Instant b) {
        if (a == null) {return b;}
        if (b == null) {return a;}
        return a.isAfter(b) ? a : b;
    }
}
