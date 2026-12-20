package io.casehub.neocortex.cognition.psyche.scoring;

public record DimensionScore(
    String dimension,
    RichnessGrade grade,
    int evidenceCount,
    int totalApplicable,
    double coveragePct,
    String detail
) {}
