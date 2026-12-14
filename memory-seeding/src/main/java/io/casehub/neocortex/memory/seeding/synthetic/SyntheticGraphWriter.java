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

    // PROVENANCE(seed.idempotencyMarker): engineering choice — the marker stamped on seeded content; the generator skips an agent that has it; register.
    static final String PROVENANCE = "cognitive-seeding";

    private SyntheticGraphWriter() {}

    public record WriteResult(int memoriesCreated, int cognitiveNodesCreated,
                              int behaviouralNodesCreated, int affectPointsCreated,
                              int driveSeedsCreated) {}

    public static WriteResult write(String agentId, String tenantId,
                                    List<SeedContentUnit> units,
                                    MindMapStore mindMapStore,
                                    CaseMemoryStore memoryStore,
                                    MoodBaseline baseline,
                                    GenerationConfig config,
                                    Map<String, Double> driveIntensities) {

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

        int driveSeeds = 0;
        if (config.generateDriveSeeds() && driveIntensities != null) {
            driveSeeds = writeDriveSeeds(agentId, tenantId, driveIntensities, mindMapStore);
        }

        return new WriteResult(memories, cognitiveNodes, behaviouralNodes, affectPoints, driveSeeds);
    }

    private static void writeFormativeMemory(String agentId, String tenantId,
                                             SeedContentUnit unit, CaseMemoryStore store) {
        // PROVENANCE(seed.memory.confidenceAndSalience): unsourced — seed memory: confidence 0.8, salience multiplier 1.0; design values; register.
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
        // PROVENANCE(seed.belief.confidence): unsourced — seed belief: stated confidence 0.8; design value; register.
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
        // PROVENANCE(seed.behavioural.confidence): unsourced — behavioural node: confidence = attractor strength; register.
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
        // PROVENANCE(seed.affectTrajectory.shape): unsourced — six daily mood points, 7 to 2 days back; sine and cosine shapes with weights 0.5 / 0.3 / 0.4; register.
        int count = 6;
        Instant now = Instant.now();
        // PROVENANCE(seed.affectTrajectory.size): unsourced — swing size = min(0.2, 0.3 x strongest attractor strength); 0.1 is never reached; register.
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

    // PROVENANCE(seed.driveGoal.text): unsourced — fixed goal wording per drive; the same for every character; register.
    private static final Map<String, String> DRIVE_GOAL_TEXT = Map.of(
            "curiosity", "Understand new things — explore what I don't yet know",
            "competence", "Be effective at what I do — build and demonstrate capability",
            "affiliation", "Connect with others — maintain meaningful relationships",
            "autonomy", "Direct my own path — make choices that reflect my values"
    );

    // PROVENANCE(seed.driveGoal.horizon): unsourced — every drive goal has horizon "ongoing"; register.
    private static final Map<String, String> DRIVE_HORIZON = Map.of(
            "curiosity", "ongoing",
            "competence", "ongoing",
            "affiliation", "ongoing",
            "autonomy", "ongoing"
    );

    private static int writeDriveSeeds(String agentId, String tenantId,
                                       Map<String, Double> driveIntensities,
                                       MindMapStore store) {
        String goalSubgraphId = ensureSubgraph(store, tenantId, SubgraphTypes.GOAL);
        int count = 0;
        for (var entry : new java.util.TreeMap<>(driveIntensities).entrySet()) {
            String drive = entry.getKey();
            double intensity = entry.getValue();
            // PROVENANCE(seed.driveGoal.threshold): unsourced — 0.3: a drive under this intensity gets no goal; design value; register.
            if (intensity < 0.3) continue;
            // PROVENANCE(seed.driveGoal.confidenceAndPriority): unsourced — drive goal: confidence and priority = drive intensity; register.
            String text = DRIVE_GOAL_TEXT.getOrDefault(drive, "Pursue " + drive);
            var node = NodeInput.of(text, goalSubgraphId)
                    .withProvenance(PROVENANCE)
                    .withConfidence(Confidence.stated(intensity, Instant.now()))
                    .withProperties(Map.of(
                            "source-drive", drive,
                            "priority", String.valueOf(intensity),
                            "horizon", DRIVE_HORIZON.getOrDefault(drive, "ongoing"),
                            "agent-id", agentId
                    ));
            store.addNode(node, tenantId);
            count++;
        }
        return count;
    }

    public static int writeAffinityGoals(String agentId, String tenantId,
                                            io.casehub.neocortex.cognitive.index.AffinityProfile affinities,
                                            MindMapStore store) {
        String goalSubgraphId = ensureSubgraph(store, tenantId, SubgraphTypes.GOAL);
        int count = 0;
        for (var affinity : affinities.seeded()) {
            // PROVENANCE(seed.affinityGoal.threshold): unsourced — 0.3: an affinity under this strength gets no goal; design value; register.
            if (affinity.strength() < 0.3) continue;
            // PROVENANCE(seed.affinityGoal.text): unsourced — affinity goal wording: authored content, else two fixed phrases; register.
            String text;
            if (affinity.content() != null) {
                text = affinity.content();
            } else if (affinity.subdomain() != null) {
                text = "Develop expertise in " + affinity.subdomain();
            } else {
                text = "Explore and grow in " + affinity.domain();
            }
            var props = new java.util.LinkedHashMap<String, String>();
            props.put("source-affinity", affinity.domain());
            if (affinity.subdomain() != null) {
                props.put("affinity-subdomain", affinity.subdomain());
            }
            // PROVENANCE(seed.affinityGoal.confidencePriorityHorizon): unsourced — affinity goal: confidence and priority = affinity strength; horizon "ongoing"; register.
            props.put("priority", String.valueOf(affinity.strength()));
            props.put("horizon", "ongoing");
            props.put("agent-id", agentId);
            var node = NodeInput.of(text, goalSubgraphId)
                    .withProvenance(PROVENANCE)
                    .withConfidence(Confidence.stated(affinity.strength(), Instant.now()))
                    .withProperties(Map.copyOf(props));
            store.addNode(node, tenantId);
            count++;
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
