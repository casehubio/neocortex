package io.casehub.neocortex.cognition.inspection;

import java.util.Objects;
import java.util.SortedSet;

public record ConcernIdentity(
        FindingCategory category,
        SortedSet<String> entityIds,
        int descriptionHash
) {
    public ConcernIdentity {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(entityIds, "entityIds");
    }

    public String concernId() {
        int hash = Objects.hash(category, entityIds, descriptionHash);
        return "concern-" + Integer.toHexString(hash);
    }
}
