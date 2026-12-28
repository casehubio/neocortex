package io.casehub.neocortex.generation.orchestrator;

import java.util.List;

public record InnerStateSkeleton(
        String id,
        String type,
        String content,
        String holder,
        String scope,
        String periodRef,
        List<String> relatedEventIds
) {
    public InnerStateSkeleton {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (type == null || type.isBlank()) throw new IllegalArgumentException("type required");
        if (relatedEventIds == null) relatedEventIds = List.of();
    }
}
