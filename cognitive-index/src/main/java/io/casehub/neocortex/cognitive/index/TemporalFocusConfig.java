package io.casehub.neocortex.cognitive.index;

import java.util.Map;

public record TemporalFocusConfig(
        double proximityScale,
        double worseningBoostCap,
        double improvingDampenFactor,
        double volatilityBoostCap,
        Map<String, Double> subgraphProximityWeights
) {
    public TemporalFocusConfig {
        subgraphProximityWeights = subgraphProximityWeights != null ? Map.copyOf(subgraphProximityWeights) : Map.of();
    }

    /** Weight for a subgraph type, matched case-insensitively (stores normalise types to lower case). */
    public double subgraphProximityWeight(String subgraphType) {
        if (subgraphType == null) {return 1.0;}
        Double exact = subgraphProximityWeights.get(subgraphType);
        if (exact != null) {return exact;}
        for (var e : subgraphProximityWeights.entrySet()) {
            if (e.getKey().equalsIgnoreCase(subgraphType)) {return e.getValue();}
        }
        return 1.0;
    }

    public TemporalFocusConfig withSubgraphProximityWeights(Map<String, Double> subgraphProximityWeights) {
        return new TemporalFocusConfig(proximityScale, worseningBoostCap, improvingDampenFactor,
                                       volatilityBoostCap, subgraphProximityWeights);
    }

    public static TemporalFocusConfig defaults() {
        return new TemporalFocusConfig(7.0, 1.0, 0.5, 0.5, Map.of());
    }
}
