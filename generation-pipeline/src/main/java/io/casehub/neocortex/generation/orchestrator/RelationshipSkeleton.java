package io.casehub.neocortex.generation.orchestrator;

import java.util.List;

public record RelationshipSkeleton(
        String entityA,
        String entityB,
        String type,
        List<String> keyEventIds,
        String arcDescription
) {
    public RelationshipSkeleton {
        if (entityA == null || entityA.isBlank()) throw new IllegalArgumentException("entityA required");
        if (entityB == null || entityB.isBlank()) throw new IllegalArgumentException("entityB required");
        if (keyEventIds == null) keyEventIds = List.of();
    }
}
