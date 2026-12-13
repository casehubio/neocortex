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
     * agent); those are never the agent's node.
     */
    public static java.util.Optional<io.casehub.neocortex.mindmap.MindMapNode> personNodeOf(
            MindMapStore store, String agentId, String tenantId) {
        return store.search(io.casehub.neocortex.mindmap.MindMapQuery.of(tenantId, 200)
                        .withType(io.casehub.neocortex.mindmap.SubgraphTypes.PERSON).withText(agentId)).stream()
                .filter(n -> !n.traits().contains("overlay"))
                .filter(n -> agentId.equals(n.name()) || agentId.equals(n.properties().get("agentId")))
                .findFirst();
    }
}
