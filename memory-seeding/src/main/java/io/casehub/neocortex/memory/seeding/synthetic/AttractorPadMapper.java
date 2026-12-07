package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.memory.seeding.PadDeriver.PadValues;

import java.util.Map;
import java.util.Set;

public final class AttractorPadMapper {

    private static final Set<String> POSITIVE_PLEASURE = Set.of(
            "approach", "trust", "persist", "explore", "accept", "proximity_seek", "self_direct");
    private static final Set<String> HIGH_AROUSAL = Set.of(
            "fight", "flight", "rebel", "assert", "active_confrontation");
    private static final Set<String> LOW_AROUSAL = Set.of(
            "freeze", "fawn", "consolidate", "submit", "resign");
    private static final Set<String> HIGH_DOMINANCE = Set.of(
            "fight", "assert", "self_direct", "rebel", "approach");
    private static final Set<String> LOW_DOMINANCE = Set.of(
            "freeze", "fawn", "submit", "depend", "comply");

    private AttractorPadMapper() {}

    public static PadValues derive(String dominantAttractor, Map<String, Double> competitionOutcomes,
                                   MoodBaseline baseline) {
        double p = POSITIVE_PLEASURE.contains(dominantAttractor) ? 0.3 : -0.3;
        double a = HIGH_AROUSAL.contains(dominantAttractor) ? 0.5
                : LOW_AROUSAL.contains(dominantAttractor) ? -0.2 : 0.2;
        double d = HIGH_DOMINANCE.contains(dominantAttractor) ? 0.4
                : LOW_DOMINANCE.contains(dominantAttractor) ? -0.4 : 0.0;

        return new PadValues(
                clamp(p + baseline.pleasure()),
                clamp(a + baseline.arousal()),
                clamp(d + baseline.dominance())
        );
    }

    private static double clamp(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }
}
