package io.casehub.neocortex.memory.experience;

/**
 * @param mentionCount how many memories across the corpus reference this entity
 * @param relationshipCount how many edges this entity has in the MindMap graph
 * @param agentId the agent whose experience is being graduated; used to resolve
 *                capacity for Cattell's (1971) Investment Theory modulation.
 *                Nullable for backward compatibility.
 */
public record GraduationContext(int corroboratingCount, int textSimilarityCount,
                                 int mentionCount, int relationshipCount,
                                 String tenantId, String agentId) {
    public GraduationContext(int corroboratingCount, int textSimilarityCount,
                             String tenantId, String agentId) {
        this(corroboratingCount, textSimilarityCount, 0, 0, tenantId, agentId);
    }

    public GraduationContext(int corroboratingCount, int textSimilarityCount,
                             String tenantId) {
        this(corroboratingCount, textSimilarityCount, 0, 0, tenantId, null);
    }

    public GraduationContext(int corroboratingCount, String tenantId) {
        this(corroboratingCount, 0, 0, 0, tenantId, null);
    }
}
