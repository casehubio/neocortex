package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.experience.FormativeExperience;
import io.casehub.neocortex.memory.mood.MoodBaseline;
import io.casehub.neocortex.memory.mood.MoodEvents;
import io.casehub.neocortex.memory.mood.MoodState;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SyntheticGraphWriter {

    static final String PROVENANCE = "cognitive-seeding";

    private SyntheticGraphWriter() {}

    public record WriteResult(int memoriesCreated, int cognitiveNodesCreated,
                              int behaviouralNodesCreated, int affectPointsCreated) {}

    public static WriteResult write(String agentId, String tenantId,
                                    List<SeedContentUnit> units,
                                    MindMapStore mindMapStore,
                                    CaseMemoryStore memoryStore,
                                    MoodBaseline baseline,
                                    GenerationConfig config) {

        String cognitiveSubgraphId = ensureSubgraph(mindMapStore, tenantId, SubgraphTypes.COGNITIVE);
        String behaviouralSubgraphId = ensureSubgraph(mindMapStore, tenantId, SubgraphTypes.BEHAVIORAL);

        int memories = 0;
        int cognitiveNodes = 0;
        int behaviouralNodes = 0;

        for (var unit : units) {
            writeFormativeMemory(agentId, tenantId, unit, memoryStore);
            memories++;

            writeCognitiveNode(agentId, tenantId, unit, mindMapStore, cognitiveSubgraphId);
            cognitiveNodes++;

            if (unit.attractorStrength() >= config.behaviouralThreshold()) {
                writeBehaviouralNode(agentId, tenantId, unit, mindMapStore, behaviouralSubgraphId);
                behaviouralNodes++;
            }
        }

        int affectPoints = 0;
        if (config.generateAffectTrajectory() && !units.isEmpty()) {
            affectPoints = writeAffectTrajectory(agentId, tenantId, baseline, units, memoryStore);
        }

        return new WriteResult(memories, cognitiveNodes, behaviouralNodes, affectPoints);
    }

    private static void writeFormativeMemory(String agentId, String tenantId,
                                             SeedContentUnit unit, CaseMemoryStore store) {
        var event = new FormativeExperience(
                agentId, tenantId, null, null,
                Instant.now(),
                unit.memoryText(),
                0.8,
                Map.of("subject", "self", "provenance", PROVENANCE),
                "synthetic:" + unit.situationId(),
                List.of(unit.category()),
                1.0, null, null,
                unit.pleasure(), unit.arousal(), unit.dominance()
        );
        store.store(ExperienceEvents.toMemoryInput(event));
    }

    private static void writeCognitiveNode(String agentId, String tenantId,
                                           SeedContentUnit unit, MindMapStore store,
                                           String subgraphId) {
        var node = NodeInput.of(unit.beliefText(), subgraphId)
                .withProvenance(PROVENANCE)
                .withConfidence(Confidence.stated(0.8, Instant.now()))
                .withPad(unit.pleasure(), unit.arousal(), unit.dominance())
                .withProperties(Map.of(
                        "cognitiveKind", "synthetic-seed",
                        "agent-id", agentId,
                        "situation-id", unit.situationId(),
                        "action-tendency", unit.actionTendency()
                ));
        store.addNode(node, tenantId);
    }

    private static void writeBehaviouralNode(String agentId, String tenantId,
                                             SeedContentUnit unit, MindMapStore store,
                                             String subgraphId) {
        var node = NodeInput.of(unit.dominantAttractor() + " (" + unit.category() + ")", subgraphId)
                .withProvenance(PROVENANCE)
                .withTraits(Set.of("CapsGenerated"))
                .withConfidence(Confidence.stated(unit.attractorStrength(), Instant.now()))
                .withProperties(Map.of(
                        "caps-node-id", unit.dominantAttractor(),
                        "category", unit.category(),
                        "dominant-input", unit.situationId(),
                        "agent-id", agentId,
                        "generation", "0",
                        "strength", String.valueOf(unit.attractorStrength())
                ));
        store.addNode(node, tenantId);
    }

    private static int writeAffectTrajectory(String agentId, String tenantId,
                                             MoodBaseline baseline,
                                             List<SeedContentUnit> units,
                                             CaseMemoryStore store) {
        int count = 6;
        Instant now = Instant.now();
        double maxPerturbation = 0.1;
        if (!units.isEmpty()) {
            var strongest = units.stream()
                    .max((a, b) -> Double.compare(a.attractorStrength(), b.attractorStrength()))
                    .get();
            maxPerturbation = Math.min(0.2, strongest.attractorStrength() * 0.3);
        }

        for (int i = 0; i < count; i++) {
            double t = (double) i / (count - 1);
            double pertP = maxPerturbation * Math.sin(t * Math.PI * 2) * 0.5;
            double pertA = maxPerturbation * Math.cos(t * Math.PI * 1.5) * 0.3;
            double pertD = maxPerturbation * Math.sin(t * Math.PI) * 0.4;

            var state = new MoodState(
                    agentId, tenantId,
                    now.minus(Duration.ofDays(7 - i)),
                    clamp(baseline.pleasure() + pertP),
                    clamp(baseline.arousal() + pertA),
                    clamp(baseline.dominance() + pertD),
                    "synthetic-baseline",
                    null, null, Map.of()
            );
            store.store(MoodEvents.toMemoryInput(state));
        }
        return count;
    }

    private static String ensureSubgraph(MindMapStore store, String tenantId, String type) {
        var existing = store.listSubgraphs(tenantId);
        for (var sg : existing) {
            if (sg.type().equals(type)) return sg.id();
        }
        return store.createSubgraph(new SubgraphInput(type, type, null), tenantId);
    }

    private static double clamp(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }
}
