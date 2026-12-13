package io.casehub.neocortex.cognition.inspection;

import java.util.Objects;

public record RemediationResult(
        InspectionFinding finding,
        RemediationOutcome outcome,
        int appliedEntities,
        int appliedRelationships,
        String reason
) {
    public RemediationResult {
        Objects.requireNonNull(finding, "finding");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(reason, "reason");
    }
}
