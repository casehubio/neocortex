package io.casehub.neocortex.cognition.inspection;

import java.util.Objects;

public record ConcernEntry(
        String concernId,
        ConcernStatus status,
        ConcernRecommendation recommendation
) {
    public ConcernEntry {
        Objects.requireNonNull(concernId, "concernId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(recommendation, "recommendation");
    }
}
