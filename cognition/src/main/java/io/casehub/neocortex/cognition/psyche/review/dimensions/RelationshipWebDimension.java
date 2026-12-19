package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class RelationshipWebDimension implements ReviewDimension {

    @Override public String name() { return "relationship-web"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Relationship Web Review\n\n");

        var relationships = ctx.memory().scan(
                new MemoryScanRequest(ctx.tenantId(), "relationship", null, null, 10000, null));
        sb.append("Total relationship memories: ").append(relationships.size()).append("\n\n");

        var byPartner = new LinkedHashMap<String, Integer>();
        for (Memory mem : relationships) {
            String partner = mem.attributes().getOrDefault("other-agent", "unknown");
            byPartner.merge(partner, 1, Integer::sum);
        }
        sb.append("## Relationships by partner\n");
        byPartner.forEach((partner, count) ->
                sb.append("- ").append(partner).append(": ").append(count).append(" memories\n"));

        Set<String> partnersLower = new LinkedHashSet<>();
        for (String p : byPartner.keySet()) partnersLower.add(p.toLowerCase());
        var personNodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        sb.append("\n## Persons without relationship memories\n");
        int missing = 0;
        for (var node : personNodes) {
            if (!SubgraphTypes.PERSON.equals(node.subgraphType())) continue;
            String nameLower = node.name().toLowerCase();
            boolean hasRelationship = partnersLower.contains(nameLower)
                    || partnersLower.stream().anyMatch(p -> p.contains(nameLower) || nameLower.contains(p));
            if (!hasRelationship) {
                sb.append("- ").append(node.name()).append("\n");
                missing++;
            }
        }
        if (missing == 0) sb.append("None\n");

        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing the relationship web of a cognitive agent after biographical import. \
                Check whether relationship memories exist for key entities, whether quality signals \
                are present, and whether trust/familiarity values are plausible given the interactions. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
