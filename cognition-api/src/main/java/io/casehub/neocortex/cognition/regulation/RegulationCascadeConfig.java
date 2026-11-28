package io.casehub.neocortex.cognition.regulation;

public record RegulationCascadeConfig(
    double regulationConfidenceThreshold,
    double regulationDominanceMargin
) {
    public RegulationCascadeConfig {
        if (regulationConfidenceThreshold < 0)
            throw new IllegalArgumentException("regulationConfidenceThreshold must be >= 0");
        if (regulationDominanceMargin < 0)
            throw new IllegalArgumentException("regulationDominanceMargin must be >= 0");
    }

    /**
     * Calibrated against the engine's own output. Attractor strength is activation above the
     * agent's resting state, and regulation strategies do not inhibit each other, so the two
     * strongest are usually close: across reference dispositions and situations the leader is
     * 0.29 to 0.87 strong and ahead by 0.01 to 0.14. A threshold of 0.3 admits a clearly engaged
     * strategy; a margin of 0.10 pins only when one strategy stands out (for example seeking
     * support with a trusted person present) and otherwise leaves the choice to the later
     * layers. Both are design values.
     */
    public static RegulationCascadeConfig defaults() {
        return new RegulationCascadeConfig(0.3, 0.10);
    }
}
