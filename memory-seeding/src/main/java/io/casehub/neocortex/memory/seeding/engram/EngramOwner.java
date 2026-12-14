package io.casehub.neocortex.memory.seeding.engram;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.platform.api.identity.PrincipalId;

/**
 * Every memory an engram import writes belongs to the agent the engram is imported for
 * ({@code ImportConfig.agentId()}). A memory with no owner is visible to no agent
 * ({@code AgentVisibility}), and before this an ownerless imported memory was shown to any agent that had
 * its subject in view.
 */
final class EngramOwner {

    private EngramOwner() {}

    static PrincipalId of(ImportConfig config) {
        return PrincipalId.agent(config.agentId());
    }

    /**
     * An imported node belongs to the agent the engram is imported for, like an imported memory. Without an
     * owner the node is visible to no agent, the imported agent included.
     * Provenance: engineering choice — access control, not a claim about minds.
     */
    static io.casehub.neocortex.mindmap.NodeInput node(io.casehub.neocortex.mindmap.NodeInput input, String agentId) {
        return input.withProperty(io.casehub.neocortex.cognitive.AgentVisibility.AGENT_ID, agentId)
                    .withPrincipalId(PrincipalId.agent(agentId));
    }

    static MemoryInput input(PrincipalId owner, Subject subject, MemoryDomain domain, String tenantId, String text) {
        return MemoryInput.ownedBy(subject, domain, tenantId, text, owner);
    }
}
