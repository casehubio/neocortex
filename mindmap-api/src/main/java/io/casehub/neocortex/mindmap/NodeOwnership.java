package io.casehub.neocortex.mindmap;

import io.casehub.neocortex.cognitive.AgentVisibility;

/**
 * {@link AgentVisibility} applied to a {@link MindMapNode}: who owns a node and which agent may see it.
 * A node with no owner is visible to nobody; a node every agent may see carries the property
 * {@code visibility=public}.
 *
 * <p>Provenance: engineering choice (access control between agents; see {@link AgentVisibility}).
 */
public final class NodeOwnership {

    private NodeOwnership() {}

    /** The owning agent's id, or null when the node has no owner. */
    public static String owner(MindMapNode node) {
        return AgentVisibility.nodeOwner(node.properties(), principalValue(node));
    }

    /** Whether the node carries the public marker. */
    public static boolean isPublic(MindMapNode node) {
        return AgentVisibility.isPublic(node.properties());
    }

    /** Whether the agent may see the node: its own, shared with it by name, or public. */
    public static boolean visibleTo(MindMapNode node, String agentId) {
        return AgentVisibility.nodeVisibleTo(agentId, node.properties(), principalValue(node), node.sharedWith());
    }

    /** Whether the node is the agent's own (not merely public or shared with it). */
    public static boolean ownedBy(MindMapNode node, String agentId) {
        return AgentVisibility.nodeOwnedBy(agentId, node.properties(), principalValue(node));
    }

    /**
     * Who an {@link AttentionSignal} about this node may be addressed to: its owner; for a public node
     * with no owner, {@link AttentionSignal#PUBLIC}; otherwise null (nobody).
     */
    public static String addressee(MindMapNode node) {
        if (node == null) return null;
        String owner = owner(node);
        if (owner != null) return owner;
        return isPublic(node) ? AttentionSignal.PUBLIC : null;
    }

    /**
     * Whether two nodes stand in the same ownership: the same owner (or both none) and the same public
     * marking. Only such nodes may be merged, or ranked and normalised against each other.
     */
    public static boolean sameOwnership(MindMapNode a, MindMapNode b) {
        return java.util.Objects.equals(owner(a), owner(b)) && isPublic(a) == isPublic(b);
    }

    private static String principalValue(MindMapNode node) {
        return node.principalId() != null ? node.principalId().value() : null;
    }
}
