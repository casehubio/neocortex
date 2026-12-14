package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.mood.MoodBaseline;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CognitiveGraphGenerator {

    // PROVENANCE(seed.neutralBaseline): unsourced — resting mood (0, 0, 0) when the defaults carry none; register.
    private static final MoodBaseline NEUTRAL_BASELINE = new MoodBaseline(0, 0, 0);

    public GenerationResult generate(GenerationRequest request) {
        if (alreadySeeded(request)) {
            return new GenerationResult(request.agentId(), request.tenantId(),
                                        0, 0, 0, 0, 0, 0, List.of(), false);
        }

        var baseline = request.defaults().moodBaseline() != null
                       ? request.defaults().moodBaseline()
                       : NEUTRAL_BASELINE;

        var state = request.capsEngine().initializeAgent(
                request.tenantId(), request.agentId(), request.disposition());
        var situations = SituationDeriver.derive(request.capsEngine().topology());

        var units = SeedContentPlanner.plan(situations, request.capsEngine(), state,
                                            baseline, request.config());

        SeedTextGenerator textGen = new TemplateTextGenerator();
        var               texted  = textGen.generate(units);

        var driveIntensities = deriveDriveIntensities(request.disposition());

        var writeResult = SyntheticGraphWriter.write(
                request.agentId(), request.tenantId(), texted,
                request.mindMapStore(), request.memoryStore(), baseline, request.config(),
                driveIntensities);

        int affinityGoals   = 0;
        var affinityProfile = request.defaults().affinityProfile();
        if (affinityProfile != null && !affinityProfile.seeded().isEmpty()) {
            affinityGoals = SyntheticGraphWriter.writeAffinityGoals(
                    request.agentId(), request.tenantId(),
                    affinityProfile, request.mindMapStore());
        }

        return new GenerationResult(
                request.agentId(), request.tenantId(),
                writeResult.memoriesCreated(),
                writeResult.cognitiveNodesCreated(),
                writeResult.behaviouralNodesCreated(),
                writeResult.affectPointsCreated(),
                writeResult.driveSeedsCreated(),
                affinityGoals,
                situations.stream().map(ArchetypalSituation::inputNodeId).toList(),
                false
        );
    }

    // PROVENANCE(seed.driveIntensity.unknownAxisValue): unsourced — an axis value not named below gives 0.5; three of five axes are read, no facet; register.
    static Map<String, Double> deriveDriveIntensities(DispositionAxes axes) {
        var drives = new LinkedHashMap<String, Double>();
        // PROVENANCE(seed.driveIntensity.curiosity.riskAppetite): unsourced — risk appetite sets the seeded curiosity intensity (0.7 / 0.5 / 0.3); design values; register.
        drives.put("curiosity", switch (axes.riskAppetite()) {
            case "bold" -> 0.7;
            case "measured" -> 0.5;
            case "conservative" -> 0.3;
            default -> 0.5;
        });
        // PROVENANCE(seed.driveIntensity.competence.riskAppetite): unsourced — risk appetite sets the seeded competence intensity (0.6 / 0.5 / 0.5); design values; register.
        drives.put("competence", switch (axes.riskAppetite()) {
            case "bold" -> 0.6;
            case "measured" -> 0.5;
            case "conservative" -> 0.5;
            default -> 0.5;
        });
        // PROVENANCE(seed.driveIntensity.affiliation.socialOrient): unsourced — social orient sets the seeded affiliation intensity (0.7 / 0.3); design values; register.
        drives.put("affiliation", switch (axes.socialOrient()) {
            case "collaborative", "facilitative" -> 0.7;
            case "independent" -> 0.3;
            default -> 0.5;
        });
        // PROVENANCE(seed.driveIntensity.autonomy.autonomy): unsourced — autonomy axis sets the seeded autonomy intensity (0.8 / 0.5 / 0.2); design values; register.
        drives.put("autonomy", switch (axes.autonomy()) {
            case "autonomous" -> 0.8;
            case "semi-autonomous" -> 0.5;
            case "directed" -> 0.2;
            default -> 0.5;
        });
        return Map.copyOf(drives);
    }

    private boolean alreadySeeded(GenerationRequest request) {
        var memories = request.memoryStore().query(
                MemoryQuery.forSubject(
                        Subject.of("agent", request.agentId()),
                        new MemoryDomain("experience"),
                        request.tenantId()
                ).withLimit(100));

        return memories.stream()
                .anyMatch(m -> SyntheticGraphWriter.PROVENANCE.equals(
                        m.attributes().get("provenance")));
    }
}
