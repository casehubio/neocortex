package io.casehub.neocortex.generation.orchestrator;

import java.util.List;

public record ReflectionSkeleton(
        String id,
        String patternDescription,
        List<String> relatedEventIds,
        List<String> relatedInnerStateIds
) {
    public ReflectionSkeleton {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (relatedEventIds == null) relatedEventIds = List.of();
        if (relatedInnerStateIds == null) relatedInnerStateIds = List.of();
    }
}
