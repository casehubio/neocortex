package io.casehub.neocortex.cognition.snapshot;

import io.casehub.neocortex.cognitive.index.prospect.Prospect;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What an agent is looking ahead to.
 *
 * @param held         prospects as of the agent's last tick, strongest first; null when it has not ticked
 * @param lastSeen     when it last ticked (idle eviction)
 * @param lastRecorded intensity last written to the affect history, per event node id
 * @param settled      event node ids the agent has seen settled
 */
public record AnticipationSnapshot(@Nullable List<Prospect> held, @Nullable Instant lastSeen,
                                   Map<String, Double> lastRecorded, Set<String> settled) {
    public AnticipationSnapshot {
        held = held != null ? List.copyOf(held) : null;
        lastRecorded = Map.copyOf(lastRecorded);
        settled = Set.copyOf(settled);
    }
}
