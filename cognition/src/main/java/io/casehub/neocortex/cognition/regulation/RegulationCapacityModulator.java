package io.casehub.neocortex.cognition.regulation;

import io.casehub.neocortex.cognitive.index.RegulationDefaults;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Bonanno &amp; Burton 2013: regulatory flexibility — adaptive adjustment based on feedback.
 * Degrades effective regulatory capacity when prior outcomes show repeated strategy failure,
 * weighted by recency (exponential decay, half-life 7 days).
 */
public class RegulationCapacityModulator {

    static final double FAILURE_EFFECTIVENESS_THRESHOLD = 0.4;
    static final double DEGRADATION_PER_FAILURE = 0.12;
    static final double MODULATOR_FLOOR = 0.20;
    // Exponential decay half-life: 7 days → λ = ln(2)/7 ≈ 0.099
    static final double DECAY_LAMBDA = Math.log(2) / 7.0;

    private RegulationCapacityModulator() {}

    public static RegulationDefaults modulate(RegulationDefaults baseline,
                                               List<RegulationOutcome> emotionOutcomes) {
        return modulate(baseline, emotionOutcomes, Instant.now());
    }

    public static RegulationDefaults modulate(RegulationDefaults baseline,
                                               List<RegulationOutcome> emotionOutcomes,
                                               Instant now) {
        if (emotionOutcomes == null || emotionOutcomes.isEmpty()) {
            return baseline;
        }

        double ccPenalty = weightedPenalty(emotionOutcomes, EmotionRegulationStrategy.COGNITIVE_CHANGE, now);
        double rmPenalty = weightedPenalty(emotionOutcomes, EmotionRegulationStrategy.RESPONSE_MODULATION, now);
        double redirectPenalty = weightedPenalty(emotionOutcomes, EmotionRegulationStrategy.ATTENTIONAL_DEPLOYMENT, now)
                              + weightedPenalty(emotionOutcomes, EmotionRegulationStrategy.SITUATION_SELECTION, now);

        return new RegulationDefaults(
                degrade(baseline.reappraisalCapacity(), ccPenalty),
                degrade(baseline.suppressionCapacity(), rmPenalty),
                degrade(baseline.redirectTendency(), redirectPenalty),
                baseline.socialRegulationTendency());
    }

    /**
     * How many of a strategy's most recent uses must all have failed (effectiveness below
     * {@link #FAILURE_EFFECTIVENESS_THRESHOLD}) before the disposition prior stops pinning it.
     * Design choice.
     */
    public static final int PRIOR_YIELD_FAILURES = 3;

    /**
     * How many of the agent's most recent outcomes for an emotion are read to find a strategy's
     * last uses. Design choice; it must not exceed what regulation history keeps per agent
     * ({@code EmotionRegulationMindMapAdapter.MAX_HISTORY_PER_AGENT}).
     */
    public static final int PRIOR_FEEDBACK_WINDOW = 20;

    /**
     * Whether the disposition prior should yield on {@code strategy} because the agent's own
     * outcomes show it failing: its last {@link #PRIOR_YIELD_FAILURES} uses for this emotion all
     * failed. Regulatory flexibility includes noticing that a strategy is not working and
     * changing it (Bonanno &amp; Burton 2013, responsiveness to feedback; published model for the
     * principle). Capacities degraded by failure change the prior's choice only where it compares
     * capacities; for an uncontrollable emotion it pins attentional deployment without reading
     * them, so without this the prior kept pinning a strategy that had failed every time, and the
     * strategies it never chose were never tried. A single success of the strategy restores the
     * prior.
     *
     * @param outcomes the agent's outcomes for the emotion, most recent first
     */
    public static boolean yieldsToFeedback(List<RegulationOutcome> outcomes, EmotionRegulationStrategy strategy) {
        if (outcomes == null || strategy == null) {return false;}
        var last = outcomes.stream().filter(o -> o.strategy() == strategy).limit(PRIOR_YIELD_FAILURES).toList();
        return last.size() == PRIOR_YIELD_FAILURES
               && last.stream().allMatch(o -> o.effectiveness() < FAILURE_EFFECTIVENESS_THRESHOLD);
    }

    static double degrade(double baseline, double totalPenalty) {
        if (totalPenalty <= 0.0) return baseline;
        double modulator = Math.max(MODULATOR_FLOOR, 1.0 - totalPenalty);
        return baseline * modulator;
    }

    static double weightedPenalty(List<RegulationOutcome> outcomes,
                                   EmotionRegulationStrategy strategy,
                                   Instant now) {
        double total = 0.0;
        for (var o : outcomes) {
            if (o.strategy() != strategy) continue;
            if (o.effectiveness() >= FAILURE_EFFECTIVENESS_THRESHOLD) continue;
            double daysSince = Duration.between(o.timestamp(), now).toHours() / 24.0;
            double weight = Math.exp(-DECAY_LAMBDA * Math.max(0, daysSince));
            total += DEGRADATION_PER_FAILURE * weight;
        }
        return total;
    }
}
