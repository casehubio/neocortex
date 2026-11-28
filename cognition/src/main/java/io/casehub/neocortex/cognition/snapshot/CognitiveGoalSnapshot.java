package io.casehub.neocortex.cognition.snapshot;

import java.time.Instant;
import java.util.Map;

/**
 * When each of an agent's goals was last surfaced, by goal node id (the surfacing cooldown).
 * The goal emotions themselves are recomputed from the knowledge graph every tick.
 */
public record CognitiveGoalSnapshot(Map<String, Instant> lastSurfaced) {
    public CognitiveGoalSnapshot {
        lastSurfaced = Map.copyOf(lastSurfaced);
    }
}
