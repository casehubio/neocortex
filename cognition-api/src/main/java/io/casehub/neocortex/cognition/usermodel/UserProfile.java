package io.casehub.neocortex.cognition.usermodel;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * What one agent holds about one other person.
 *
 * <p>Three values about the relationship, each its own quantity:
 * <ul>
 *   <li>{@link #acquaintance()} — how well the agent knows the other: how much of them it has seen. It
 *       grows with every exchange whatever its tone (a persistent tormentor is known well) and is derived
 *       from {@link #totalInteractions}, so it is not stored.</li>
 *   <li>{@link #familiarityScore} — how warmly the agent holds the other (closeness, liking): the value
 *       the stage tiers stranger / acquaintance / familiar / friend / confidant are read against. Pleasant
 *       and neutral exposure raise it, unpleasant exposure does not (see
 *       {@code UserModelOrchestrator.computeFamiliarity}). It is never above acquaintance.</li>
 *   <li>{@link #trust} — how far the agent trusts the other ({@link RelationalTrust}).</li>
 * </ul>
 * The stage reads the lesser of familiarity and trust.
 */
public record UserProfile(
        String agentId,
        String subjectId,
        String tenantId,
        String relationshipStage,
        double familiarityScore,
        int totalInteractions,
        int positiveSignals,
        int negativeSignals,
        int neutralSignals,
        Instant lastInteraction,
        Instant profileCreated,
        @Nullable Instant lastSynthesised,
        @Nullable String communicationStyle,
        @Nullable String topicsOfInterest,
        @Nullable String preferences,
        @Nullable String synthesisNotes,
        Map<String, String> metadata,
        @Nullable RelationalTrust trust) {

    /**
     * How fast acquaintance builds: after {@code n} exchanges it is {@code 1 − 1 / (1 + n × rate)}, half
     * known after 10 exchanges. The volume term familiarity has always used. Design choice.
     */
    public static final double ACQUAINTANCE_RATE = 0.1;

    public UserProfile {
        Objects.requireNonNull(agentId, "agentId required");
        Objects.requireNonNull(subjectId, "subjectId required");
        Objects.requireNonNull(tenantId, "tenantId required");
        Objects.requireNonNull(relationshipStage, "relationshipStage required");
        Objects.requireNonNull(lastInteraction, "lastInteraction required");
        Objects.requireNonNull(profileCreated, "profileCreated required");
        Objects.requireNonNull(metadata, "metadata required");
        metadata = Map.copyOf(metadata);
    }

    /** A profile with no trust held yet (no good or bad exchange observed). */
    public UserProfile(String agentId, String subjectId, String tenantId, String relationshipStage,
                       double familiarityScore, int totalInteractions, int positiveSignals, int negativeSignals,
                       int neutralSignals, Instant lastInteraction, Instant profileCreated,
                       @Nullable Instant lastSynthesised, @Nullable String communicationStyle,
                       @Nullable String topicsOfInterest, @Nullable String preferences,
                       @Nullable String synthesisNotes, Map<String, String> metadata) {
        this(agentId, subjectId, tenantId, relationshipStage, familiarityScore, totalInteractions, positiveSignals,
             negativeSignals, neutralSignals, lastInteraction, profileCreated, lastSynthesised, communicationStyle,
             topicsOfInterest, preferences, synthesisNotes, metadata, null);
    }

    /**
     * How well the agent knows the other, in [0, 1): {@link #acquaintanceFor} of the exchanges observed.
     * Rises with every exchange whatever its tone; does not fade with absence (design choice: nothing the
     * agent has learned about the other is forgotten at the time scales modelled). Not stored, derived
     * from {@link #totalInteractions}.
     */
    public double acquaintance() {
        return acquaintanceFor(totalInteractions);
    }

    /** Acquaintance after {@code exchanges} observed exchanges: {@code 1 − 1 / (1 + exchanges × ACQUAINTANCE_RATE)}. */
    public static double acquaintanceFor(int exchanges) {
        if (exchanges <= 0) {return 0.0;}
        return 1.0 - 1.0 / (1.0 + exchanges * ACQUAINTANCE_RATE);
    }
}
