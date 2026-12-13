package io.casehub.neocortex.mindmap;

import io.casehub.platform.api.identity.PrincipalId;

import java.util.List;

/**
 * A read view of a {@link MindMapStore} holding only what one agent may see ({@link NodeOwnership}): its
 * own nodes, nodes shared with it and nodes marked public, and the edges whose two ends are both such
 * nodes. With a null agent the view holds public nodes only — what may be said to every agent.
 *
 * <p>Use it wherever a tenant-wide graph computation (orphans, centrality, goal ranking, a decomposer's
 * context) produces something that is then shown to, or stored for, one agent: the computation then
 * cannot name or count another agent's private node. Writes pass through unchanged.
 *
 * <p>Provenance: engineering choice (access control between agents).
 */
public final class AgentScopedMindMapStore extends AbstractForwardingMindMapStore {

    private final String agentId;

    private AgentScopedMindMapStore(MindMapStore delegate, String agentId) {
        super(delegate);
        this.agentId = agentId;
    }

    /** The view for {@code agentId}; with a null agent, the public-only view. */
    public static MindMapStore forAgent(MindMapStore store, String agentId) {
        if (store instanceof AgentScopedMindMapStore scoped) {
            return new AgentScopedMindMapStore(scoped.delegate(), agentId);
        }
        return new AgentScopedMindMapStore(store, agentId);
    }

    /** The view of what every agent may see: public-marked nodes only. */
    public static MindMapStore publicOnly(MindMapStore store) {
        return forAgent(store, null);
    }

    private boolean visible(MindMapNode node) {
        return node != null && NodeOwnership.visibleTo(node, agentId);
    }

    private boolean visibleId(String nodeId, String tenantId) {
        try {
            return visible(delegate().getNode(nodeId, tenantId));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private List<MindMapEdge> visibleEdges(List<MindMapEdge> edges, String tenantId) {
        return edges.stream()
                    .filter(e -> visibleId(e.sourceNodeId(), tenantId) && visibleId(e.targetNodeId(), tenantId))
                    .toList();
    }

    @Override
    public MindMapNode getNode(String nodeId, String tenantId) {
        MindMapNode node = delegate().getNode(nodeId, tenantId);
        return visible(node) ? node : null;
    }

    @Override
    public MindMapNode resolveNode(String nameOrAlias, String subgraphId, String tenantId) {
        MindMapNode node = delegate().resolveNode(nameOrAlias, subgraphId, tenantId);
        if (node == null || visible(node)) return node;
        // The name resolved to a node this agent may not see. Several agents can each hold a node of the
        // same name: look for one of that name the agent may see (its own before a public one).
        if (nameOrAlias == null) return null;
        MindMapQuery byText = MindMapQuery.of(tenantId, 200).withText(nameOrAlias);
        if (subgraphId != null) byText = byText.withSubgraphId(subgraphId);
        MindMapNode shared = null;
        for (MindMapNode candidate : search(byText)) {
            if (!nameOrAlias.equalsIgnoreCase(candidate.name()) || !visible(candidate)) continue;
            if (agentId != null && NodeOwnership.ownedBy(candidate, agentId)) return candidate;
            if (shared == null) shared = candidate;
        }
        return shared;
    }

    @Override
    public List<MindMapNode> nodesIn(String subgraphId, String tenantId) {
        return delegate().nodesIn(subgraphId, tenantId).stream().filter(this::visible).toList();
    }

    @Override
    public List<MindMapNode> nodesWithoutEdges(String subgraphId, String tenantId) {
        return nodesIn(subgraphId, tenantId).stream()
                                            .filter(n -> neighbors(n.id(), tenantId).isEmpty())
                                            .toList();
    }

    @Override
    public List<MindMapEdge> bridgeEdges(String subgraphId, String tenantId, PrincipalId callerPrincipal) {
        return visibleEdges(delegate().bridgeEdges(subgraphId, tenantId, callerPrincipal), tenantId);
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String tenantId, PrincipalId callerPrincipal) {
        return visibleEdges(delegate().neighbors(nodeId, tenantId, callerPrincipal), tenantId);
    }

    @Override
    public List<MindMapEdge> neighbors(String nodeId, String edgeType, String tenantId, PrincipalId callerPrincipal) {
        return visibleEdges(delegate().neighbors(nodeId, edgeType, tenantId, callerPrincipal), tenantId);
    }

    @Override
    public List<MindMapNode> search(MindMapQuery query) {
        // For an agent the limit counts after the agent rule (the store's owner-aware query).
        if (agentId != null) {return delegate().searchVisibleTo(query, agentId);}
        return publicMatches(query, query.limit());
    }

    @Override
    public List<MindMapNode> searchVisibleTo(MindMapQuery query, String otherAgentId) {
        // What both this view's agent and the named agent may see.
        return search(query.withLimit(Integer.MAX_VALUE)).stream()
                .filter(n -> NodeOwnership.visibleTo(n, otherAgentId)).limit(query.limit()).toList();
    }

    @Override
    public java.util.Set<String> ownerIds(MindMapQuery query) {
        var owners = new java.util.TreeSet<String>();
        for (MindMapNode n : search(query.withLimit(Integer.MAX_VALUE))) {
            String owner = NodeOwnership.owner(n);
            if (owner != null) {owners.add(owner);}
        }
        return owners;
    }

    /** Public nodes matching the query, the limit counted after the public rule. */
    private List<MindMapNode> publicMatches(MindMapQuery query, int want) {
        return delegate().search(query.withPropertyFilter(
                io.casehub.neocortex.cognitive.AgentVisibility.PROPERTY,
                io.casehub.neocortex.cognitive.AgentVisibility.PUBLIC).withLimit(want)).stream()
                .filter(this::visible).toList();
    }
}
