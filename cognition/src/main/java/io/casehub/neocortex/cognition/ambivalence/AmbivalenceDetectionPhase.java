package io.casehub.neocortex.cognition.ambivalence;

import io.casehub.neocortex.cognition.dissonance.TensionSnapshot;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ConsolidationPhase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AmbivalenceDetectionPhase implements ConsolidationPhase {

    private final MindMapStore store;
    private final AmbivalenceDetectionConfig config;
    private final ConcurrentHashMap<String, List<TensionSnapshot>> cache = new ConcurrentHashMap<>();

    public AmbivalenceDetectionPhase(MindMapStore store, AmbivalenceDetectionConfig config) {
        this.store = store;
        this.config = config;
    }

    @Override
    public String name() { return "ambivalence-detection"; }

    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        if (!config.enabled()) return;

        var subgraphs = store.listSubgraphs(tenantId);
        var cognitiveSubgraphs = subgraphs.stream()
            .filter(sg -> SubgraphTypes.COGNITIVE.equals(sg.type()))
            .toList();
        if (cognitiveSubgraphs.isEmpty()) return;

        var stancesByAgent = new LinkedHashMap<String, List<MindMapNode>>();

        for (var sg : cognitiveSubgraphs) {
            for (var node : store.nodesIn(sg.id(), tenantId)) {
                if (!node.traits().contains(StanceConstants.STANCE_TRAIT)) continue;
                var agentId = node.property("agent-id").orElse(null);
                if (agentId == null) continue;
                stancesByAgent.computeIfAbsent(agentId, k -> new ArrayList<>()).add(node);
            }
        }

        for (var entry : stancesByAgent.entrySet()) {
            var agentId = entry.getKey();
            var stances = entry.getValue();
            var snapshots = detectAmbivalence(stances);
            var cacheKey = agentId + ":" + tenantId;
            if (snapshots.isEmpty()) {
                cache.remove(cacheKey);
            } else {
                cache.put(cacheKey, snapshots);
            }
        }
    }

    public List<TensionSnapshot> cachedAmbivalenceSnapshots(String agentId, String tenantId) {
        return cache.getOrDefault(agentId + ":" + tenantId, List.of());
    }

    public AmbivalenceDetectionConfig config() { return config; }

    private List<TensionSnapshot> detectAmbivalence(List<MindMapNode> stances) {
        var bySubject = new LinkedHashMap<String, Map<String, MindMapNode>>();
        for (var stance : stances) {
            var subjectId = stance.property(StanceConstants.SUBJECT_ID_PROP).orElse(null);
            if (subjectId == null) continue;

            String direction = stance.traits().contains(StanceConstants.APPROACH_TRAIT)
                    ? StanceConstants.APPROACH_TRAIT
                    : stance.traits().contains(StanceConstants.AVOIDANCE_TRAIT)
                        ? StanceConstants.AVOIDANCE_TRAIT
                        : null;
            if (direction == null) continue;

            bySubject.computeIfAbsent(subjectId, k -> new LinkedHashMap<>())
                     .put(direction, stance);
        }

        var snapshots = new ArrayList<TensionSnapshot>();
        for (var subjectEntry : bySubject.entrySet()) {
            var directions = subjectEntry.getValue();
            var approach = directions.get(StanceConstants.APPROACH_TRAIT);
            var avoidance = directions.get(StanceConstants.AVOIDANCE_TRAIT);
            if (approach == null || avoidance == null) continue;

            double approachIntensity = AmbivalenceComputation.intensity(
                    approach.pleasure(), approach.arousal(), approach.dominance());
            double avoidanceIntensity = AmbivalenceComputation.intensity(
                    avoidance.pleasure(), avoidance.arousal(), avoidance.dominance());
            double strength = AmbivalenceComputation.griffinAmbivalence(
                    approachIntensity, avoidanceIntensity);

            if (strength < config.minimumSignalThreshold()) continue;

            String subjectName = approach.property(StanceConstants.SUBJECT_NAME_PROP)
                    .orElse(subjectEntry.getKey());

            snapshots.add(new TensionSnapshot(
                null,
                AmbivalencePromptSection.TENSION_TYPE,
                approach.id(), avoidance.id(),
                approach.property("description").orElse(approach.name()),
                avoidance.property("description").orElse(avoidance.name()),
                strength,
                "Approach/avoidance ambivalence toward " + subjectName,
                Map.of(), Map.of()
            ));
        }

        return snapshots;
    }
}
