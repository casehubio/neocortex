package io.casehub.neocortex.generation.orchestrator;

import java.util.List;

public record EventSkeleton(
        String id,
        String description,
        String when,
        String where,
        List<String> participantRefs,
        String confidence
) {
    public EventSkeleton {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("description required");
        if (participantRefs == null) participantRefs = List.of();
        if (confidence == null) confidence = "inferred";
    }
}
