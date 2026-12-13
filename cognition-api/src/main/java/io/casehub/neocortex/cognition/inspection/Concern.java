package io.casehub.neocortex.cognition.inspection;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record Concern(
        String concernId,
        FindingCategory category,
        ConcernStatus status,
        ConcernRecommendation recommendation,
        String description,
        String question,
        String llmResponse,
        List<String> affectedEntityIds,
        Map<String, String> context,
        Instant createdAtRun,
        Instant lastUpdatedAtRun
) {
    public Concern {
        Objects.requireNonNull(concernId, "concernId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(recommendation, "recommendation");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(llmResponse, "llmResponse");
        affectedEntityIds = List.copyOf(affectedEntityIds);
        context = Map.copyOf(context);
        Objects.requireNonNull(createdAtRun, "createdAtRun");
        Objects.requireNonNull(lastUpdatedAtRun, "lastUpdatedAtRun");
    }
}
