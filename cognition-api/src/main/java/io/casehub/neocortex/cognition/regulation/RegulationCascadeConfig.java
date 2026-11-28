package io.casehub.neocortex.cognition.regulation;

/**
 * Thresholds of the CAPS layer of the regulation cascade.
 *
 * @param regulationConfidenceThreshold the strongest regulation output must reach this strength
 *                                      before the network's view is used at all
 * @param regulationDominanceMargin     lead the strongest coping output needs over the next before
 *                                      the coping loop takes it (the regulation layer no longer
 *                                      uses a margin; see {@code regulationChoiceTemperature})
 * @param regulationChoiceTemperature   temperature of the soft choice among regulation outputs:
 *                                      a strategy whose strength is higher by this much is chosen
 *                                      e (about 2.7) times as often
 */
public record RegulationCascadeConfig(
    double regulationConfidenceThreshold,
    double regulationDominanceMargin,
    double regulationChoiceTemperature
) {
    public RegulationCascadeConfig {
        if (regulationConfidenceThreshold < 0)
            throw new IllegalArgumentException("regulationConfidenceThreshold must be >= 0");
        if (regulationDominanceMargin < 0)
            throw new IllegalArgumentException("regulationDominanceMargin must be >= 0");
        if (!(regulationChoiceTemperature > 0))
            throw new IllegalArgumentException("regulationChoiceTemperature must be > 0");
    }

    /** The two thresholds with the default choice temperature. */
    public RegulationCascadeConfig(double regulationConfidenceThreshold, double regulationDominanceMargin) {
        this(regulationConfidenceThreshold, regulationDominanceMargin, DEFAULT_CHOICE_TEMPERATURE);
    }

    /**
     * Temperature of the soft choice among regulation outputs. Choosing among actions with
     * probability proportional to exp(value / temperature) is the softmax (Boltzmann) action
     * selection of reinforcement learning (Sutton &amp; Barto 1998, §2.3: published model); its value here
     * is a design choice. At 0.05 a strategy ahead by the old dominance margin of 0.10 is chosen
     * e² ≈ 7.4 times as often as the one behind it, so a clear leader is still chosen nearly
     * always, while one whose strength has fallen below the others is tried less and less.
     */
    public static final double DEFAULT_CHOICE_TEMPERATURE = 0.05;

    /**
     * Calibrated against the engine's own output. Attractor strength is activation above the
     * agent's resting state, and regulation strategies do not inhibit each other, so the two
     * strongest are usually close: across reference dispositions and situations the leader is
     * 0.29 to 0.87 strong and ahead by 0.01 to 0.14. A threshold of 0.3 admits a clearly engaged
     * strategy; a margin of 0.10 (coping) pins only when one strategy stands out. Both are design
     * values.
     */
    public static RegulationCascadeConfig defaults() {
        return new RegulationCascadeConfig(0.3, 0.10, DEFAULT_CHOICE_TEMPERATURE);
    }
}
