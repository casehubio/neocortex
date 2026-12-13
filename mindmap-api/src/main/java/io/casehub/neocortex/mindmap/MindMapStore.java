package io.casehub.neocortex.mindmap;

import io.casehub.platform.api.identity.PrincipalId;

import java.util.List;
import java.util.Set;

public interface MindMapStore {

    void registerVocabulary(MindMapVocabulary vocabulary);

    default List<EdgeTypeDefinition> registeredEdgeTypes() {
        return List.of();
    }


    String addNode(NodeInput input, String tenantId);

    MindMapNode getNode(String nodeId, String tenantId);

    void updateNode(String nodeId, NodeUpdate update, String tenantId);

    String addEdge(EdgeInput input, String tenantId);

    default List<String> addNodes(List<NodeInput> inputs, String tenantId) {
        return inputs.stream().map(i -> addNode(i, tenantId)).toList();
    }

    default List<String> addEdges(List<EdgeInput> inputs, String tenantId) {
        return inputs.stream().map(i -> addEdge(i, tenantId)).toList();
    }


    MindMapEdge getEdge(String edgeId, String tenantId);

    void removeEdge(String edgeId, String tenantId);

    void addAlias(String nodeId, String alias, String tenantId);

    void removeAlias(String nodeId, String alias, String tenantId);

    default Set<String> getAliases(String nodeId, String tenantId) {
        return Set.of();
    }

    MindMapNode resolveNode(String nameOrAlias, String subgraphId, String tenantId);

    MergeResult mergeNodes(String keepNodeId, String removeNodeId, String tenantId);

    String createSubgraph(SubgraphInput input, String tenantId);

    MindMapSubgraph getSubgraph(String subgraphId, String tenantId);

    void updateSubgraph(String subgraphId, String rootNodeId, String tenantId);

    List<MindMapSubgraph> listSubgraphs(String tenantId);


    List<MindMapNode> nodesIn(String subgraphId, String tenantId);

    default List<MindMapNode> nodesWithoutEdges(String subgraphId, String tenantId) {
        return nodesIn(subgraphId, tenantId).stream()
                                            .filter(n -> neighbors(n.id(), tenantId).isEmpty())
                                            .toList();
    }


    List<MindMapEdge> bridgeEdges(String subgraphId, String tenantId, PrincipalId callerPrincipal);

    default List<MindMapEdge> bridgeEdges(String subgraphId, String tenantId) {
        return bridgeEdges(subgraphId, tenantId, null);
    }

    List<MindMapEdge> neighbors(String nodeId, String tenantId, PrincipalId callerPrincipal);

    default List<MindMapEdge> neighbors(String nodeId, String tenantId) {
        return neighbors(nodeId, tenantId, (PrincipalId) null);
    }

    List<MindMapEdge> neighbors(String nodeId, String edgeType, String tenantId, PrincipalId callerPrincipal);

    default List<MindMapEdge> neighbors(String nodeId, String edgeType, String tenantId) {
        return neighbors(nodeId, edgeType, tenantId, null);
    }

    List<MindMapNode> search(MindMapQuery query);

    /**
     * {@link #search} on behalf of one agent: only nodes the agent may see (its own, those shared with
     * it, and those the host marked public — {@link NodeOwnership#visibleTo}), with the query's limit
     * counted <b>after</b> that rule. A plain {@code search} followed by a filter lets another agent's
     * volume use up the limit and hide the agent's own nodes.
     *
     * <p>This default is correct on any backend: it asks again with a larger limit until it has enough
     * visible nodes or the store has no more matches. A backend should override it to apply the rule
     * inside its query. Callers with no agent (host and tenant-level readers) use {@link #search}, whose
     * meaning is unchanged.
     * Provenance: engineering choice — access control; the growth factor only bounds the number of
     * round trips.
     */
    default List<MindMapNode> searchVisibleTo(MindMapQuery query, String agentId) {
        java.util.Objects.requireNonNull(agentId, "agentId");
        int want = query.limit();
        int limit = want;
        while (true) {
            List<MindMapNode> page = search(query.withLimit(limit));
            List<MindMapNode> visible = page.stream()
                                            .filter(n -> NodeOwnership.visibleTo(n, agentId))
                                            .limit(want)
                                            .toList();
            if (visible.size() >= want || page.size() < limit || limit == Integer.MAX_VALUE) {
                return visible;
            }
            limit = limit > Integer.MAX_VALUE / 4 ? Integer.MAX_VALUE : limit * 4;
        }
    }

    /**
     * The distinct owners ({@link NodeOwnership#owner}) of <b>all</b> nodes matching the query, whatever
     * its limit. For tenant-level phases that work agent by agent: they list the owners here and then
     * query per agent, so no agent is left out because others hold more nodes.
     */
    default java.util.Set<String> ownerIds(MindMapQuery query) {
        int limit = Math.max(query.limit(), 256);
        while (true) {
            List<MindMapNode> page = search(query.withLimit(limit));
            if (page.size() < limit || limit == Integer.MAX_VALUE) {
                var owners = new java.util.TreeSet<String>();
                for (MindMapNode n : page) {
                    String owner = NodeOwnership.owner(n);
                    if (owner != null) {owners.add(owner);}
                }
                return owners;
            }
            limit = limit > Integer.MAX_VALUE / 4 ? Integer.MAX_VALUE : limit * 4;
        }
    }

    void supersede(String targetId, String supersedingId, String reason, String tenantId);

    void reinstate(String targetId, String tenantId);

    SupersessionStatus getSupersessionStatus(String targetId, String tenantId);

    int eraseNode(String nodeId, String tenantId);

    int eraseSubgraph(String subgraphId, String tenantId);

    int eraseEntity(String entityName, String tenantId);

    int eraseEntityAcrossTenants(String entityName, Set<String> tenantIds);

    Set<MindMapCapability> capabilities();

    default void requireCapability(MindMapCapability capability) {
        if (!capabilities().contains(capability))
            throw new MindMapCapabilityException(capability);
    }
}
