package io.casehub.neocortex.memory.relationship;

import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import java.util.List;

public final class RelationshipQuery {

    private RelationshipQuery() {}

    /**
     * The relationship memories of both parties, each with anyone. This is a tenant-level read: it returns
     * the other party's own memories too, so nothing that acts for one agent may use it to form that
     * agent's view. For one agent's view of another use {@link #forAgent} and keep the memories for which
     * {@link #isAbout} holds.
     */
    public static MemoryQuery forPair(String agentId, String otherAgentId, String tenantId) {
        return new MemoryQuery(
            List.of(agentId, otherAgentId), RelationshipEvents.DOMAIN, tenantId,
            null, null, 50, null, MemoryOrder.CHRONOLOGICAL);
    }

    public static MemoryQuery forAgent(String agentId, String tenantId) {
        return new MemoryQuery(
            List.of(agentId), RelationshipEvents.DOMAIN, tenantId,
            null, null, 50, null, MemoryOrder.CHRONOLOGICAL);
    }

    /** Whether a relationship memory records an event with {@code otherAgentId} (its {@code other-agent} attribute). */
    public static boolean isAbout(io.casehub.neocortex.memory.Memory memory, String otherAgentId) {
        return otherAgentId != null
                && otherAgentId.equals(memory.attributes().get(RelationshipAttributeKeys.OTHER_AGENT));
    }

    public static MemoryQuery search(String agentId, String tenantId, String question) {
        return new MemoryQuery(
            List.of(agentId), RelationshipEvents.DOMAIN, tenantId,
            null, question, 20, null, MemoryOrder.RELEVANCE);
    }
}
