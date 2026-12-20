package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.mindmap.MindMapQuery;

import java.util.List;
import java.util.Map;

public final class CapsCoherenceDimension implements ReviewDimension {

    @Override public String name() { return "caps-coherence"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# CAPS/Personality Coherence Review\n\n");

        var topology = ctx.caps().topology();
        sb.append("## Topology\n");
        sb.append("- Nodes: ").append(topology.nodes().size()).append("\n");
        sb.append("- Connections: ").append(topology.connections().size()).append("\n\n");

        sb.append("## Disposition properties from graph\n");
        var nodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        for (var node : nodes) {
            Map<String, String> props = node.properties() != null ? node.properties() : Map.of();
            var dispositionProps = props.entrySet().stream()
                    .filter(e -> e.getKey().startsWith("disposition.") || e.getKey().startsWith("personality."))
                    .toList();
            if (!dispositionProps.isEmpty()) {
                sb.append("- **").append(node.name()).append("**: ");
                dispositionProps.forEach(e -> sb.append(e.getKey()).append("=").append(e.getValue()).append(", "));
                sb.append("\n");
            }
        }

        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing CAPS/personality coherence in a cognitive system. \
                Check whether the CAPS topology weights align with the disposition profile, \
                whether behavioural attractors match personality, and whether the \
                disposition-to-CAPS derivation produced sensible weights. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
