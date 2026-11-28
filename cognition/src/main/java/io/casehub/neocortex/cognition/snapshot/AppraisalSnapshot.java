package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.HabituationState;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * An agent's appraisal state as plain values.
 *
 * <p>The appraisal is stored as it was made, with the instant it was made; the fading of the
 * felt emotion is applied on read, so a restored agent feels what is left of it at the time the
 * clock then shows.
 *
 * @param result             the last appraisal, unfaded
 * @param resultAt           when it was made
 * @param fresh              whether it was made by the last tick (what regulation and learning act on)
 * @param habituation        stimulus repetition counts and novelty
 * @param lastSeen           when each stimulus (by normalised hash) was last met, for spontaneous recovery
 * @param concernSalience    concern salience of the last perceived situation
 * @param channelWeights     expression channel weights of the last appraisal
 * @param regulatedNarrative the felt-state wording regulation wrote for the last appraisal
 * @param resultEventRef     journal reference of the tick that made the appraisal, as text
 * @param inputActivations   situation classification of the last observation (CAPS input activations)
 * @param lastTick           when the agent was last appraised (idle eviction)
 */
public record AppraisalSnapshot(@Nullable AppraisalResult result, @Nullable Instant resultAt, boolean fresh,
                                @Nullable HabituationState habituation, Map<String, Instant> lastSeen,
                                @Nullable Map<String, Double> concernSalience,
                                @Nullable ChannelWeights channelWeights, @Nullable String regulatedNarrative,
                                @Nullable String resultEventRef, @Nullable Map<String, Double> inputActivations,
                                @Nullable Instant lastTick) {
    public AppraisalSnapshot {
        lastSeen = Map.copyOf(lastSeen);
        concernSalience = concernSalience != null ? Map.copyOf(concernSalience) : null;
        inputActivations = inputActivations != null ? Map.copyOf(inputActivations) : null;
    }

    /** Expression channel weights (Barrett 2017 channels). */
    public record ChannelWeights(double somatic, double attentional, double temporal, double actionTendency) {}
}
