package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.SubgraphInput;

public final class SubgraphUtils {

    private SubgraphUtils() {}

    public static String ensureSubgraph(MindMapStore store, String type, String tenantId) {
        return ensureSubgraph(store, type, type, tenantId);
    }

    public static String ensureSubgraph(MindMapStore store, String name, String type,
                                         String tenantId) {
        return store.listSubgraphs(tenantId).stream()
            .filter(s -> type.equals(s.type()))
            .map(MindMapSubgraph::id)
            .findFirst()
            .orElseGet(() -> store.createSubgraph(
                new SubgraphInput(name, type, null), tenantId));
    }

    public static String ensureNamedSubgraph(MindMapStore store, String name, String type,
                                              String tenantId) {
        return store.listSubgraphs(tenantId).stream()
            .filter(s -> type.equals(s.type()) && name.equals(s.name()))
            .map(MindMapSubgraph::id)
            .findFirst()
            .orElseGet(() -> store.createSubgraph(
                new SubgraphInput(name, type, null), tenantId));
    }

    /**
     * The cognitive subgraph that is this agent's: the one named {@code cognitive-<agentId>} (the name the
     * pipeline's own writers use), else the cognitive subgraph in which the agent already owns a node
     * ({@code agent-id}), else null. Never a subgraph whose name or id merely contains the agent id, and
     * never "the first cognitive subgraph of the tenant", which may be another agent's.
     *
     * <p>Provenance: engineering choice (which subgraph one agent's derived nodes are filed in).
     */
    public static String cognitiveSubgraphOf(MindMapStore store, String tenantId, String agentId) {
        var cognitive = store.listSubgraphs(tenantId).stream()
            .filter(sg -> io.casehub.neocortex.mindmap.SubgraphTypes.COGNITIVE.equals(sg.type()))
            .toList();
        String ownName = "cognitive-" + agentId;
        for (var sg : cognitive) {
            if (ownName.equals(sg.name())) return sg.id();
        }
        for (var sg : cognitive) {
            boolean holdsOwn = store.nodesIn(sg.id(), tenantId).stream()
                .anyMatch(n -> io.casehub.neocortex.mindmap.NodeOwnership.ownedBy(n, agentId));
            if (holdsOwn) return sg.id();
        }
        return null;
    }

    /**
     * The person node that stands for this agent: a node in a {@code person} subgraph, not an overlay,
     * whose name is the agent id or whose {@code agentId} property is the agent id. A text search for the
     * agent id also returns nodes that merely mention it (a longer id, another agent's overlay about this
     * agent); those are never the agent's node. Nor is a node that another agent owns.
     */
    public static java.util.Optional<io.casehub.neocortex.mindmap.MindMapNode> personNodeOf(
            MindMapStore store, String agentId, String tenantId) {
        var query = io.casehub.neocortex.mindmap.MindMapQuery.of(tenantId, 200)
                .withType(io.casehub.neocortex.mindmap.SubgraphTypes.PERSON).withText(agentId);
        java.util.function.Predicate<io.casehub.neocortex.mindmap.MindMapNode> standsForAgent =
                n -> !n.traits().contains("overlay")
                        && (agentId.equals(n.name()) || agentId.equals(n.properties().get("agentId")));
        // The agent's own node or one the host marked public first (the owner-aware query: what other
        // agents keep about this agent does not use up the limit) ...
        var visible = store.searchVisibleTo(query, agentId).stream().filter(standsForAgent).findFirst();
        if (visible.isPresent()) { return visible; }
        // ... else a host-seeded node with no owner at all. Never a node another agent owns: the private
        // node an observer keeps for this agent in its own view is that observer's, not this agent's self.
        // Provenance: engineering choice — access control, not a claim about minds.
        return store.search(query).stream()
                .filter(standsForAgent)
                .filter(n -> io.casehub.neocortex.mindmap.NodeOwnership.owner(n) == null)
                .findFirst();
    }

    /**
     * A tenant-level phase's read of every agent's nodes: the query is run once per owning agent
     * ({@code agent-id}), so its limit counts per agent and no agent is left out because others hold
     * more nodes. Matching nodes with no {@code agent-id} are added from one plain query (they are
     * nobody's, so their cap hides nothing of any agent's).
     * Provenance: engineering choice — access control, not a claim about minds.
     */
    public static java.util.List<io.casehub.neocortex.mindmap.MindMapNode> perAgent(
            io.casehub.neocortex.mindmap.MindMapStore store, io.casehub.neocortex.mindmap.MindMapQuery query) {
        var result = new java.util.ArrayList<io.casehub.neocortex.mindmap.MindMapNode>();
        for (String agentId : store.ownerIds(query.withRequiredProperty("agent-id"))) {
            result.addAll(store.search(query.withPropertyFilter("agent-id", agentId)));
        }
        for (var n : store.search(query)) {
            if (n.property("agent-id").isEmpty()) {result.add(n);}
        }
        return result;
    }
}
