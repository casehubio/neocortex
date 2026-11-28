package io.casehub.neocortex.cognition.temporal;

import io.casehub.neocortex.memory.ReflectionEntry;

import java.util.List;

public interface ReflectionRetrievalOrchestrator {
    void tick(String agentId, String tenantId);

    /** Reflections of the most recently ticked agent. Only meaningful when one agent uses this instance. */
    List<ReflectionEntry> lastReflections();

    /**
     * Reflections retrieved by this agent's last tick. Implementations that serve several agents
     * must override this; the default keeps single-agent implementations working.
     */
    default List<ReflectionEntry> lastReflections(String agentId, String tenantId) {
        return lastReflections();
    }
}
