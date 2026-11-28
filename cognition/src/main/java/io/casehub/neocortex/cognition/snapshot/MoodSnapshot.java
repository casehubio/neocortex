package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.memory.mood.MoodState;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * An agent's mood as plain values.
 *
 * @param baseline        null when the agent has no mood yet; the resting point mood decays toward, fixed when the agent's mood was first created
 * @param currentMood     mood as of its last tick
 * @param lastTick        when mood last ticked (decay since then is applied on the next tick); null if never
 * @param lastActivity    when a signal was last recorded
 * @param pendingSignals  signals recorded and not yet applied by a tick, oldest first
 * @param standingBiases  standing pulls on the settling point, by source: [pleasure, arousal, dominance]
 * @param lastTickCall    when {@code tick} was last called for the agent (idle eviction); null if never
 */
public record MoodSnapshot(@Nullable MoodBaseline baseline, @Nullable MoodState currentMood, @Nullable Instant lastTick,
                           @Nullable Instant lastActivity, List<Signal> pendingSignals,
                           Map<String, List<Double>> standingBiases, @Nullable Instant lastTickCall) {

    public MoodSnapshot {
        pendingSignals = List.copyOf(pendingSignals);
        standingBiases = Map.copyOf(standingBiases);
    }

    /**
     * A mood signal waiting to be applied. {@code kind} is {@code INTERACTION_APPRAISAL},
     * {@code DIRECT_SHIFT} or {@code REGULATED_SHIFT}; the last two fields are set only for a
     * regulated shift.
     */
    public record Signal(String kind, double pleasureDelta, double arousalDelta, double dominanceDelta,
                         @Nullable String cause, @Nullable String regulationStrategy,
                         io.casehub.neocortex.cognitive.@Nullable EmotionType targetEmotion) {}
}
