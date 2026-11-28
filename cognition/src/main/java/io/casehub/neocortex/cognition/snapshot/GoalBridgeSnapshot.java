package io.casehub.neocortex.cognition.snapshot;

import java.util.Map;
import java.util.Set;

/**
 * Which of an agent's registered goals have been written to the knowledge graph, and as which node.
 */
public record GoalBridgeSnapshot(Set<String> persistedNames, Map<String, String> nameToNodeId) {
    public GoalBridgeSnapshot {
        persistedNames = Set.copyOf(persistedNames);
        nameToNodeId = Map.copyOf(nameToNodeId);
    }
}
