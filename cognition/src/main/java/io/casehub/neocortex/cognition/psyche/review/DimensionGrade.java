package io.casehub.neocortex.cognition.psyche.review;

import java.util.List;
import java.util.Objects;

public record DimensionGrade(
        String dimension,
        Grade grade,
        List<Finding> findings,
        String summary
) {
    public DimensionGrade {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(grade, "grade");
        findings = List.copyOf(findings);
        Objects.requireNonNull(summary, "summary");
    }
}
