package io.casehub.neocortex.cognition.inspection;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ConcernSnapshot(
        String tenantId,
        Instant runTimestamp,
        List<ConcernEntry> entries
) {
    public ConcernSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(runTimestamp, "runTimestamp");
        entries = List.copyOf(entries);
    }
}
