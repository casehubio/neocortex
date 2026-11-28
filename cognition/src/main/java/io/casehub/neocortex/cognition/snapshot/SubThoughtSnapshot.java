package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognition.subthought.SubThought;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * An agent's sub-thoughts.
 *
 * @param current         sub-thoughts of the last observation; null when there have been none
 * @param observationHash the hash stored with them
 * @param async           sub-thoughts delivered by asynchronous enrichment and not yet expired; null when none
 * @param asyncAt         when they were delivered
 */
public record SubThoughtSnapshot(@Nullable List<SubThought> current, @Nullable String observationHash,
                                 @Nullable List<SubThought> async, @Nullable Instant asyncAt) {
    public SubThoughtSnapshot {
        current = current != null ? List.copyOf(current) : null;
        async = async != null ? List.copyOf(async) : null;
    }
}
