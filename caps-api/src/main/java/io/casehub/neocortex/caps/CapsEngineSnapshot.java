package io.casehub.neocortex.caps;

import java.util.List;
import java.util.Objects;

/**
 * What a CAPS engine holds for one tenant: every agent's learned state (weights, node states,
 * generation), ordered by agent id. The save-point form of an engine (see
 * {@code io.casehub.neocortex.cognitive.world.Snapshottable}); the topology is configuration and is
 * not in it.
 */
public record CapsEngineSnapshot(String tenantId, List<AgentCapsState> agents) {
    public CapsEngineSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        agents = List.copyOf(agents);
    }
}
