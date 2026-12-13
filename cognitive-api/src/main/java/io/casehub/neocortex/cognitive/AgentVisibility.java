package io.casehub.neocortex.cognitive;

import java.util.Map;
import java.util.Set;

/**
 * Whether one agent may see a node, goal or memory that lives in a store shared by every agent of a tenant.
 *
 * <p>The rule, for everything that ends up in an agent's prompt or state:
 * <ul>
 *   <li>content owned by the agent is visible to it;</li>
 *   <li>content owned by another agent is not, unless it was shared with the agent by name;</li>
 *   <li>content with <b>no owner is visible to nobody</b>;</li>
 *   <li>content the host means every agent to see carries the public marker
 *       {@code visibility=public} ({@link #PROPERTY}, {@link #PUBLIC}) as a node property or a memory
 *       attribute.</li>
 * </ul>
 *
 * <p>A node's owner is its {@code agent-id} property ({@link #AGENT_ID}); when that is absent, its principal
 * when the principal is an agent ({@code agent:<id>}). A memory's owner is its principal.
 *
 * <p>The stores themselves ({@link PrincipalVisibility}) still return ownerless records to every caller: a
 * store cannot know whether a tenant-level reader (consolidation, a save point) or an agent is asking. The
 * readers that work for one agent apply this rule on top.
 *
 * <p>Provenance: engineering choice. This is access control between agents, not a claim about minds. "No
 * owner means nobody" is chosen over "no owner means everybody" because the pipeline's own writers once
 * left the owner out of one agent's private content, and a forgotten owner must fail closed.
 */
public final class AgentVisibility {

    /** Name of the node property and memory attribute that carries the public marker. */
    public static final String PROPERTY = "visibility";

    /** Value of {@link #PROPERTY} that makes content visible to every agent of the tenant. */
    public static final String PUBLIC = "public";

    /** Node property that names the owning agent (bare agent id). */
    public static final String AGENT_ID = "agent-id";

    private static final String AGENT_PRINCIPAL_PREFIX = "agent:";

    private AgentVisibility() {}

    /** The principal value of an agent, {@code agent:<id>}: the one form an owner or observer id is stored in. */
    public static String principalOf(String agentId) {
        return AGENT_PRINCIPAL_PREFIX + agentId;
    }

    /** True when the properties (or memory attributes) carry the public marker. */
    public static boolean isPublic(Map<String, String> properties) {
        return properties != null && PUBLIC.equals(properties.get(PROPERTY));
    }

    /**
     * The agent that owns a node, or null when it has no owner. {@code agent-id} wins; without it, an agent
     * principal ({@code agent:<id>}) names the owner. A non-agent principal is not an agent owner.
     */
    public static String nodeOwner(Map<String, String> properties, String principalValue) {
        String owner = properties != null ? properties.get(AGENT_ID) : null;
        if (owner != null && !owner.isBlank()) return owner;
        if (principalValue != null && principalValue.startsWith(AGENT_PRINCIPAL_PREFIX)) {
            return principalValue.substring(AGENT_PRINCIPAL_PREFIX.length());
        }
        return null;
    }

    /** Whether {@code agentId} may see a node with these properties, principal and share list. */
    public static boolean nodeVisibleTo(String agentId, Map<String, String> properties,
                                        String principalValue, Set<String> sharedWith) {
        if (isPublic(properties)) return true;
        if (agentId == null) return false;
        String owner = nodeOwner(properties, principalValue);
        if (agentId.equals(owner)) return true;
        return sharedWith != null && sharedWith.contains(principalOf(agentId));
    }

    /** Whether a node is the agent's own: owned by it, not merely public or shared with it. */
    public static boolean nodeOwnedBy(String agentId, Map<String, String> properties, String principalValue) {
        return agentId != null && agentId.equals(nodeOwner(properties, principalValue));
    }

    /**
     * Whether {@code agentId} may see a memory with this owner principal, share list and attributes.
     * A memory with no principal is visible only when its attributes carry the public marker.
     */
    public static boolean memoryVisibleTo(String agentId, String ownerPrincipalValue,
                                          Set<String> sharedWith, Map<String, String> attributes) {
        if (isPublic(attributes)) return true;
        if (agentId == null || ownerPrincipalValue == null) return false;
        String me = principalOf(agentId);
        if (ownerPrincipalValue.equals(me)) return true;
        return sharedWith != null && sharedWith.contains(me);
    }
}
