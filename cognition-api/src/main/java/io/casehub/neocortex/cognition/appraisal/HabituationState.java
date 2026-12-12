package io.casehub.neocortex.cognition.appraisal;

import java.util.HashMap;
import java.util.Map;

public record HabituationState(
        Map<String, Integer> observationCounts,
        Map<String, Double> noveltyScores) {
    public HabituationState {
        observationCounts = observationCounts != null ? Map.copyOf(observationCounts) : Map.of();
        noveltyScores = noveltyScores != null ? Map.copyOf(noveltyScores) : Map.of();
    }

    public static HabituationState empty() {
        return new HabituationState(Map.of(), Map.of());
    }

    /**
     * One more observation of {@code hash} whose appraisal gave no novelty: counted, with no novelty score
     * written (an earlier score is kept). An absent check is absent; readers of {@link #noveltyScores()} state
     * their own neutral for a hash with no score.
     */
    public HabituationState withObservation(String hash) {
        var counts = new HashMap<>(observationCounts);
        counts.merge(hash, 1, Integer::sum);
        return new HabituationState(counts, noveltyScores);
    }

    public HabituationState withObservation(String hash, double novelty) {
        var counts = new HashMap<>(observationCounts);
        counts.merge(hash, 1, Integer::sum);
        var scores = new HashMap<>(noveltyScores);
        scores.put(hash, novelty);
        return new HabituationState(counts, scores);
    }
}
