package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

public final class GraphStructureDimension implements ReviewDimension {

    private static final Set<String> EXPECTED_TYPES = Set.of(
            SubgraphTypes.PERSON, SubgraphTypes.GOAL, SubgraphTypes.COGNITIVE,
            SubgraphTypes.BEHAVIORAL, SubgraphTypes.PLACE, SubgraphTypes.ORGANISATION,
            SubgraphTypes.CONCEPT, SubgraphTypes.ACTIVITY, SubgraphTypes.GENERAL);

    @Override public String name() { return "graph-structure"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Graph Structure Review\n\n");
        var nodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        sb.append("Total nodes: ").append(nodes.size()).append("\n\n");

        var typeCounts = new LinkedHashMap<String, Integer>();
        for (var node : nodes) {
            String type = node.subgraphType() != null ? node.subgraphType() : "untyped";
            typeCounts.merge(type, 1, Integer::sum);
        }
        sb.append("## Nodes by subgraph type\n");
        typeCounts.forEach((type, count) -> sb.append("- ").append(type).append(": ").append(count).append("\n"));

        var subgraphs = ctx.mindMap().listSubgraphs(ctx.tenantId());
        var presentTypes = subgraphs.stream().map(s -> s.type()).collect(java.util.stream.Collectors.toSet());
        var missing = EXPECTED_TYPES.stream().filter(t -> !presentTypes.contains(t)).sorted().toList();
        if (!missing.isEmpty()) {
            sb.append("\n## Missing subgraph types\n");
            missing.forEach(t -> sb.append("- ").append(t).append("\n"));
        }

        sb.append("\n## Orphan nodes (no edges)\n");
        int orphanCount = 0;
        for (var node : nodes) {
            if (ctx.mindMap().neighbors(node.id(), ctx.tenantId()).isEmpty()) {
                sb.append("- ").append(node.name()).append(" (").append(node.subgraphType()).append(")\n");
                orphanCount++;
            }
        }
        if (orphanCount == 0) sb.append("None\n");

        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing the graph structure of a cognitive knowledge graph after biographical import.
                Identify: orphan nodes that should be connected, missing subgraph types that indicate gaps \
                in the import, isolated clusters that lack bridges to the main graph, and structural issues \
                that would impair cognitive processing. Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
