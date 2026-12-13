package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryOwnership;

/**
 * Which agent an experience memory belongs to. A tenant-level consolidation phase scans every agent's
 * experiences in one pass; whatever it derives from one of them (a count, a node, a goal, a signal) belongs
 * to that agent and to nobody else.
 *
 * <p>The owner is the memory's agent principal; without one, the memory's subject, because experiences are
 * stored under the agent that had them (the rule {@code ExperienceConsolidationPhase} graduates by).
 */
final class ExperienceOwner {

    private ExperienceOwner() {}

    /** The owning agent's bare id, or null when it cannot be told. */
    static String of(Memory memory) {
        String byPrincipal = MemoryOwnership.agentIdOf(memory.principalId());
        if (byPrincipal != null) return byPrincipal;
        if (memory.subject() != null && memory.subject().id() != null && !memory.subject().id().isBlank()) {
            return memory.subject().id();
        }
        return null;
    }
}
