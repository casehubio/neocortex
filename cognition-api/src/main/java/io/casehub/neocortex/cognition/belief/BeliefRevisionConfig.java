package io.casehub.neocortex.cognition.belief;

public record BeliefRevisionConfig(
        boolean enabled,
        double beliefDecayPerContradiction,
        double beliefSupersessionThreshold,
        double revisedBeliefInitialConfidence,
        double beliefReinforcementStep,
        int schemaMinContradictions,
        double defaultResistanceFactor,
        double reinforcementScale
) {
    public BeliefRevisionConfig(boolean enabled, double beliefDecayPerContradiction,
                                double beliefSupersessionThreshold, double revisedBeliefInitialConfidence) {
        this(enabled, beliefDecayPerContradiction, beliefSupersessionThreshold,
             revisedBeliefInitialConfidence, 0.05, 3, 0.3, 0.1);
    }

    public BeliefRevisionConfig(boolean enabled, double beliefDecayPerContradiction,
                                double beliefSupersessionThreshold, double revisedBeliefInitialConfidence,
                                double beliefReinforcementStep, int schemaMinContradictions) {
        this(enabled, beliefDecayPerContradiction, beliefSupersessionThreshold,
             revisedBeliefInitialConfidence, beliefReinforcementStep, schemaMinContradictions, 0.3, 0.1);
    }

    public static BeliefRevisionConfig defaults() {
        return new BeliefRevisionConfig(true, 0.15, 0.3, 0.6, 0.05, 3, 0.3, 0.1);
    }
}
