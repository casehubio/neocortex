package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.coping.CopingState;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.regulation.EmotionRegulationStrategy;
import io.casehub.neocortex.cognition.regulation.StrategyFailureSignal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * An agent's emotion regulation state as plain values.
 *
 * @param result         the last regulation outcome
 * @param failureSignal  a strategy-failure signal waiting for the next regulation episode
 * @param copingState    the outcome of the last coping episode
 * @param monitor        the effectiveness run of the strategy in use
 * @param trajectories   the agent's readings of others' emotional state, oldest first, by the other's id:
 *                       each reading is [positive, neutral, distressed]
 */
public record RegulationSnapshot(@Nullable Result result, @Nullable StrategyFailureSignal failureSignal,
                                 @Nullable CopingState copingState, @Nullable Monitor monitor,
                                 Map<String, List<List<Double>>> trajectories) {
    public RegulationSnapshot {
        var copy = new java.util.LinkedHashMap<String, List<List<Double>>>();
        trajectories.forEach((k, v) -> copy.put(k, v.stream().map(List::copyOf).toList()));
        trajectories = java.util.Collections.unmodifiableMap(copy);
    }

    /** A regulation outcome. */
    public record Result(EmotionRegulationStrategy strategy, List<String> targetEmotions, List<String> targetDrives,
                         double peakOriginalIntensity, double regulatedIntensity, double effectiveness,
                         String narrative, @Nullable DriveAxis regulationAxis,
                         @Nullable String environmentalDirective, @Nullable String targetAgentId) {
        public Result {
            targetEmotions = List.copyOf(targetEmotions);
            targetDrives = List.copyOf(targetDrives);
        }
    }

    /** The run of effectiveness for the strategy currently in use. */
    public record Monitor(EmotionRegulationStrategy strategy, double initialEffectiveness,
                          double lastEffectiveness, int consecutiveDeclines) {}
}
