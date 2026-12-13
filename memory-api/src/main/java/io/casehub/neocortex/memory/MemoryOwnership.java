package io.casehub.neocortex.memory;

import io.casehub.neocortex.cognitive.AgentVisibility;
import io.casehub.platform.api.identity.PrincipalId;

import java.util.List;

/**
 * {@link AgentVisibility} applied to a {@link Memory}: which agent may be shown a memory.
 *
 * <p>The stores return a memory with no owner to every caller. A reader that builds one agent's prompt or
 * state applies this on top: the agent sees a memory only when it owns it, it is shared with the agent,
 * or it carries the attribute {@code visibility=public}. A memory with no owner is visible to nobody.
 *
 * <p>Provenance: engineering choice (access control between agents; see {@link AgentVisibility}).
 */
public final class MemoryOwnership {

    private MemoryOwnership() {}

    /** Whether {@code agentId} may be shown the memory. */
    public static boolean visibleTo(Memory memory, String agentId) {
        return AgentVisibility.memoryVisibleTo(agentId,
                memory.principalId() != null ? memory.principalId().value() : null,
                memory.sharedWith(), memory.attributes());
    }

    /**
     * The bare agent id of an agent principal, or null for no principal or one that is not an agent
     * (a tenant-level reader, for which the agent rule does not apply).
     */
    public static String agentIdOf(PrincipalId principal) {
        if (principal == null) return null;
        String value = principal.value();
        return value.startsWith("agent:") ? value.substring("agent:".length()) : null;
    }

    /** The memories {@code viewer} may be shown; all of them when the viewer is not an agent. */
    public static List<Memory> visibleTo(List<Memory> memories, PrincipalId viewer) {
        String agentId = agentIdOf(viewer);
        if (agentId == null) return memories;
        return memories.stream().filter(m -> visibleTo(m, agentId)).toList();
    }
}
