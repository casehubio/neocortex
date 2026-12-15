package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.mood.MoodBaseline;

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

        // No drive intensity is derived from the disposition here: the same words already move each drive's
        // level every tick (DriveComposer), and one trait acting twice on one want was shown in the pipeline
        // (docs/research/2026-12-13-motive-system-protocol.md sections 17 to 19).
        var writeResult = SyntheticGraphWriter.write(
                request.agentId(), request.tenantId(), texted,
                request.mindMapStore(), request.memoryStore(), baseline, request.config());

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
