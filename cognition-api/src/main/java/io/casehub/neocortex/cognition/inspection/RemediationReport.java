package io.casehub.neocortex.cognition.inspection;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record RemediationReport(
        String tenantId,
        Instant remediatedAt,
        List<RemediationResult> results,
        Map<RemediationOutcome, Integer> outcomeSummary
) {
    public RemediationReport {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(remediatedAt, "remediatedAt");
        results = List.copyOf(results);
        outcomeSummary = Map.copyOf(outcomeSummary);
    }
}
