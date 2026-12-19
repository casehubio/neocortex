package io.casehub.neocortex.cognition.psyche.review;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record Finding(
        String dimension,
        Severity severity,
        String description,
        List<String> affectedEntities,
        @Nullable String suggestedFix
) {
    public Finding {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(description, "description");
        affectedEntities = List.copyOf(affectedEntities);
    }
}
