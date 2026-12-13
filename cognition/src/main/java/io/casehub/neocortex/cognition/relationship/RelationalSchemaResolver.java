package io.casehub.neocortex.cognition.relationship;

import io.casehub.neocortex.cognitive.index.RelationalSchema;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.OverlayRef;
import org.jspecify.annotations.Nullable;

public class RelationalSchemaResolver {

    private final MindMapStore store;

    public RelationalSchemaResolver(MindMapStore store) {
        this.store = store;
    }

    public @Nullable RelationalSchema resolve(String observerAgentId, String targetAgentId, String tenantId) {
        var peopleSg = store.listSubgraphs(tenantId).stream()
                .filter(sg -> SubgraphTypes.PERSON.equals(sg.type()) || SubgraphTypes.PERSON.equals(sg.name()))
                .findFirst();
        if (peopleSg.isEmpty()) return null;

        var nodes = store.nodesIn(peopleSg.get().id(), tenantId);

        var overlay = overlayOf(nodes, observerAgentId, targetAgentId);
        return overlay == null ? null : RelationalSchema.fromProperties(overlay.properties());
    }

    /**
     * The observer's overlay about the target, among the nodes of a person subgraph: the overlay keyed by the
     * observer whose shared node stands for the target. Several nodes may stand for one target (each
     * observer's own private node for that person, or one the host seeded as public), so the overlay is
     * found from the observer's side and never by taking the first node that stands for the target.
     * Provenance: engineering choice — access control, not a claim about minds.
     */
    public static io.casehub.neocortex.mindmap.@Nullable MindMapNode overlayOf(
            java.util.List<? extends io.casehub.neocortex.mindmap.MindMapNode> personNodes,
            String observerAgentId, String targetAgentId) {
        var targetNodeIds = new java.util.HashSet<String>();
        for (var node : personNodes) {
            if (node.traits().contains("overlay")) continue;
            if (targetAgentId.equals(node.property("agentId").orElse(null))) targetNodeIds.add(node.id());
        }
        for (var overlay : personNodes) {
            if (!overlay.traits().contains("overlay")) continue;
            if (!observerAgentId.equals(overlay.property(OverlayRef.AGENT_ID).orElse(null))) continue;
            var sharedId = OverlayRef.sharedNodeId(overlay).orElse(null);
            if (sharedId != null && targetNodeIds.contains(sharedId)) return overlay;
        }
        return null;
    }
}
