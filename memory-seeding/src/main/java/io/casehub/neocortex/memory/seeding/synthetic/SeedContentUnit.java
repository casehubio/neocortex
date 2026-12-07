package io.casehub.neocortex.memory.seeding.synthetic;

import java.util.Map;

public record SeedContentUnit(
        String situationId,
        String category,
        String dominantAttractor,
        double attractorStrength,
        Map<String, Double> competitionOutcomes,
        double pleasure,
        double arousal,
        double dominance,
        String actionTendency,
        String seedDomain,
        String memoryText,
        String beliefText
) {
    public SeedContentUnit {
        competitionOutcomes = Map.copyOf(competitionOutcomes);
    }

    public SeedContentUnit withTexts(String memoryText, String beliefText) {
        return new SeedContentUnit(situationId, category, dominantAttractor, attractorStrength,
                competitionOutcomes, pleasure, arousal, dominance, actionTendency, seedDomain,
                memoryText, beliefText);
    }
}
