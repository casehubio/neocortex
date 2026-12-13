package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.inspection.InspectionSeverity;

public record QualityRemediationConfig(
    int maxPerPass,
    InspectionSeverity minSeverity
) {}
