package io.casehub.neocortex.caps;

import java.util.Map;

/**
 * Builds the per-node teaching values a learning episode carries.
 *
 * <p>The node ids are those of the species topology. A teaching value for a node the topology
 * does not contain is ignored by the engine.
 */
public final class TeachingSignals {

    /** Expectation that the present cues are followed by reward (bipolar: negative = reward withheld). */
    public static final String REINFORCEMENT_EXPECTATION = "reinforcement_expectation";
    /** Expectation that the present cues are followed by punishment. */
    public static final String PUNISHMENT_EXPECTATION = "punishment_expectation";
    /** Behavioural approach system: engaged by cues for reward (Gray &amp; McNaughton 2000). */
    public static final String BAS_ACTIVATION = "BAS_activation";
    /** Behavioural inhibition system: engaged by cues for punishment and by goal conflict. */
    public static final String BIS_ACTIVATION = "BIS_activation";
    /** Fight-flight-freeze system: engaged by fear. */
    public static final String FFFS_ACTIVATION = "FFFS_activation";

    /** Outcomes weaker than this carry no information about what the cues predict. */
    public static final double NEUTRAL_BAND = 0.05;

    private TeachingSignals() {}

    /**
     * Teaching values for an episode known only by how it turned out.
     *
     * <p>A good outcome is what the reward expectation and the approach system should have
     * predicted, and it is evidence that the punishment the cues might have signalled did not
     * arrive (safety learning), so the punishment expectation, the inhibition system and the
     * fear system are all taught zero. In the delta rule that is extinction as Rescorla and
     * Wagner (1972) have it: the cue's weight falls when the predicted outcome is absent. It
     * does not model extinction as new inhibitory learning that leaves the original
     * association intact (Bouton 2004), so there is no spontaneous recovery or renewal. A bad outcome is the mirror image. A neutral outcome says
     * nothing and returns no teaching values.
     *
     * @param valence how the episode turned out, in [-1, 1]
     */
    public static Map<String, Double> fromOutcome(double valence) {
        double v = Math.max(-1.0, Math.min(1.0, valence));
        if (Math.abs(v) < NEUTRAL_BAND) {
            return Map.of();
        }
        if (v > 0) {
            // The fear system is named too: a good outcome while threat cues were present is
            // an extinction trial for those cues. Only cues active in the episode are credited.
            return Map.of(REINFORCEMENT_EXPECTATION, v,
                          BAS_ACTIVATION, v,
                          PUNISHMENT_EXPECTATION, 0.0,
                          BIS_ACTIVATION, 0.0,
                          FFFS_ACTIVATION, 0.0);
        }
        return Map.of(REINFORCEMENT_EXPECTATION, v,
                      PUNISHMENT_EXPECTATION, -v,
                      BIS_ACTIVATION, -v,
                      BAS_ACTIVATION, 0.0);
    }

    /**
     * Teaching value for an action whose result is known: in this situation, the action
     * (an output node such as a regulation or coping strategy) worked to this degree.
     *
     * @param actionNodeId output node of the action that was taken
     * @param effectiveness how well it worked, in [0, 1]
     */
    public static Map<String, Double> forActionOutcome(String actionNodeId, double effectiveness) {
        return Map.of(actionNodeId, Math.max(0.0, Math.min(1.0, effectiveness)));
    }
}
