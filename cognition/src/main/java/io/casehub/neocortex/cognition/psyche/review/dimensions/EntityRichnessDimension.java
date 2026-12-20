package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class EntityRichnessDimension implements ReviewDimension {

    private static final Set<String> ENTITY_TYPES = Set.of(
            SubgraphTypes.PERSON, SubgraphTypes.PLACE,
            SubgraphTypes.ORGANISATION, SubgraphTypes.CONCEPT);

    @Override public String name() { return "entity-richness"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Entity Richness Review\n\n");
        var nodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));

        sb.append("## Entity analysis\n");
        int thinCount = 0;
        for (MindMapNode node : nodes) {
            if (node.subgraphType() == null || !ENTITY_TYPES.contains(node.subgraphType())) continue;

            int edgeCount = ctx.mindMap().neighbors(node.id(), ctx.tenantId()).size();
            Map<String, String> props = node.properties() != null ? node.properties() : Map.of();
            long nonLifecycleProps = props.keySet().stream()
                    .filter(k -> !k.startsWith("lifecycle.")).count();
            int traitCount = node.traits() != null ? node.traits().size() : 0;

            boolean thin = edgeCount < 3 || nonLifecycleProps < 2;
            if (thin) thinCount++;

            sb.append("- **").append(node.name()).append("** (").append(node.subgraphType()).append(")")
                    .append(": edges=").append(edgeCount)
                    .append(", props=").append(nonLifecycleProps)
                    .append(", traits=").append(traitCount)
                    .append(thin ? " [THIN]" : "")
                    .append("\n");
        }

        sb.append("\nTotal thin entities: ").append(thinCount).append("\n");
        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing entity richness in a cognitive knowledge graph. \
                Thin entities (few edges, sparse properties) indicate gaps in the biographical import. \
                Identify: entities that are underdeveloped relative to their role in the subject's life, \
                missing traits, missing properties, and entities that should be richer given their centrality. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
