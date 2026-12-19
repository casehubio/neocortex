package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.mindmap.MindMapQuery;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TemporalCoherenceDimension implements ReviewDimension {

    @Override public String name() { return "temporal-coherence"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Temporal Coherence Review\n\n");

        var nodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        int nodesWithLifecycle = 0;
        var issues = new ArrayList<String>();

        for (var node : nodes) {
            Map<String, String> props = node.properties() != null ? node.properties() : Map.of();
            var lifecycleProps = props.entrySet().stream()
                    .filter(e -> e.getKey().startsWith("lifecycle."))
                    .toList();

            if (lifecycleProps.isEmpty()) continue;
            nodesWithLifecycle++;

            sb.append("- **").append(node.name()).append("** (").append(node.subgraphType()).append("): ");
            lifecycleProps.forEach(e -> sb.append(e.getKey()).append("=").append(e.getValue()).append(", "));
            sb.append("\n");

            String born = props.get("lifecycle.born");
            String died = props.get("lifecycle.died");
            if (born != null && died != null && born.compareTo(died) > 0) {
                issues.add(node.name() + ": born (" + born + ") after died (" + died + ")");
            }

            if (node.validFrom() != null && node.validUntil() != null
                    && node.validFrom().isAfter(node.validUntil())) {
                issues.add(node.name() + ": validFrom after validUntil");
            }
        }

        sb.append("\nNodes with lifecycle dates: ").append(nodesWithLifecycle).append("\n");
        if (!issues.isEmpty()) {
            sb.append("\n## Detected issues\n");
            issues.forEach(i -> sb.append("- ").append(i).append("\n"));
        }

        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing temporal coherence in a cognitive knowledge graph. \
                Check whether lifecycle dates are consistent (born before died, conceived before completed), \
                whether validFrom/validUntil are logical, whether event ordering doesn't contradict, \
                and whether temporal coverage spans the subject's life. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
