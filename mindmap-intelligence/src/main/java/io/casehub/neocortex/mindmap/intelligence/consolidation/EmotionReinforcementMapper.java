package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.TeachingSignals;
import io.casehub.neocortex.cognitive.EmotionType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Maps an experienced emotion to the CAPS nodes it is evidence about.
 *
 * <p>An emotion the agent actually felt says which internal systems were engaged in that
 * situation, and how strongly. Those become the teaching values for learning: the cues that
 * were present come to predict that engagement. The mapping of emotions to affect systems
 * follows reinforcement sensitivity theory (Gray &amp; McNaughton 2000): fear engages the
 * fight-flight-freeze system, anxiety-like and loss emotions the inhibition system, and
 * reward emotions the approach system. The mappings to self and other models are a design
 * heuristic, not taken from a published model.
 *
 * <p>Each entry is a weight in [-1, 1]; the teaching value is that weight times the
 * emotion's intensity.
 */
public final class EmotionReinforcementMapper {

    private static final String SELF_WORTH = "self_worth";
    private static final String SELF_EFFICACY = "self_efficacy";
    private static final String OTHER_RELIABILITY = "other_reliability";
    private static final String OTHER_SAFETY = "other_safety";

    private static final Map<EmotionType, Map<String, Double>> MAPPINGS;

    static {
        var m = new EnumMap<EmotionType, Map<String, Double>>(EmotionType.class);

        var fear = Map.of(TeachingSignals.FFFS_ACTIVATION, 1.0,
                          TeachingSignals.BIS_ACTIVATION, 1.0,
                          TeachingSignals.PUNISHMENT_EXPECTATION, 1.0);
        m.put(EmotionType.FEAR, fear);
        m.put(EmotionType.FEARS_CONFIRMED, fear);

        var loss = Map.of(TeachingSignals.BIS_ACTIVATION, 1.0,
                          TeachingSignals.PUNISHMENT_EXPECTATION, 1.0,
                          TeachingSignals.REINFORCEMENT_EXPECTATION, -1.0);
        m.put(EmotionType.DISTRESS, loss);
        m.put(EmotionType.DISAPPOINTMENT, loss);

        var reward = Map.of(TeachingSignals.BAS_ACTIVATION, 1.0,
                            TeachingSignals.REINFORCEMENT_EXPECTATION, 1.0);
        m.put(EmotionType.HOPE, reward);
        m.put(EmotionType.INTEREST, reward);
        m.put(EmotionType.JOY, reward);
        m.put(EmotionType.SATISFACTION, reward);
        m.put(EmotionType.GRATIFICATION, reward);
        m.put(EmotionType.GLOATING, reward);

        // Relief: the feared outcome did not arrive.
        m.put(EmotionType.RELIEF, Map.of(TeachingSignals.BAS_ACTIVATION, 1.0,
                                         TeachingSignals.PUNISHMENT_EXPECTATION, 0.0,
                                         TeachingSignals.BIS_ACTIVATION, 0.0));

        m.put(EmotionType.PRIDE, Map.of(TeachingSignals.BAS_ACTIVATION, 1.0,
                                        SELF_WORTH, 1.0,
                                        SELF_EFFICACY, 1.0));

        var selfBlame = Map.of(TeachingSignals.BIS_ACTIVATION, 1.0, SELF_WORTH, -1.0);
        m.put(EmotionType.SHAME, selfBlame);
        m.put(EmotionType.REMORSE, selfBlame);

        var otherPraise = Map.of(TeachingSignals.BAS_ACTIVATION, 1.0, OTHER_RELIABILITY, 1.0);
        m.put(EmotionType.ADMIRATION, otherPraise);
        m.put(EmotionType.GRATITUDE, otherPraise);
        m.put(EmotionType.LOVE, Map.of(TeachingSignals.BAS_ACTIVATION, 1.0,
                                       OTHER_RELIABILITY, 1.0,
                                       OTHER_SAFETY, 1.0));
        m.put(EmotionType.HAPPY_FOR, Map.of(TeachingSignals.BAS_ACTIVATION, 1.0));

        var otherBlame = Map.of(OTHER_RELIABILITY, -1.0);
        m.put(EmotionType.REPROACH, otherBlame);
        m.put(EmotionType.ANGER, otherBlame);
        m.put(EmotionType.RESENTMENT, otherBlame);
        m.put(EmotionType.HATE, Map.of(OTHER_RELIABILITY, -1.0, OTHER_SAFETY, -1.0));

        m.put(EmotionType.PITY, Map.of(TeachingSignals.BIS_ACTIVATION, 1.0));

        MAPPINGS = Map.copyOf(m);
    }

    private EmotionReinforcementMapper() {}

    /**
     * Teaching values for an emotion felt at the given intensity.
     *
     * @param type      the emotion that was experienced
     * @param intensity how strongly, in [0, 1]
     * @return node id to teaching value; never empty for a known emotion
     */
    public static Map<String, Double> targetsFor(EmotionType type, double intensity) {
        var mapping = MAPPINGS.get(type);
        if (mapping == null) {
            throw new IllegalArgumentException("No reinforcement mapping for: " + type);
        }
        double i = Math.max(0.0, Math.min(1.0, intensity));
        var targets = new HashMap<String, Double>();
        mapping.forEach((node, weight) -> targets.put(node, weight * i));
        return Map.copyOf(targets);
    }
}
