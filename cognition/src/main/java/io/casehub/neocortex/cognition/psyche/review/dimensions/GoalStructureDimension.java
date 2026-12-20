package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.List;
import java.util.Map;

public final class GoalStructureDimension implements ReviewDimension {

    @Override public String name() { return "goal-structure"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Goal Structure Review\n\n");

        var allNodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        var goals = allNodes.stream()
                .filter(n -> SubgraphTypes.GOAL.equals(n.subgraphType()))
                .toList();

        sb.append("Total goals: ").append(goals.size()).append("\n\n");
        for (var goal : goals) {
            Map<String, String> props = goal.properties() != null ? goal.properties() : Map.of();
            int edgeCount = ctx.mindMap().neighbors(goal.id(), ctx.tenantId()).size();
            sb.append("- **").append(goal.name()).append("**")
                    .append(": edges=").append(edgeCount)
                    .append(", horizon=").append(props.getOrDefault("horizon", "?"))
                    .append(", status=").append(props.getOrDefault("status", "?"))
                    .append(", urgency=").append(props.getOrDefault("urgency", "?"))
                    .append(", priority=").append(props.getOrDefault("priority", "?"))
                    .append(edgeCount == 0 ? " [ISOLATED]" : "")
                    .append("\n");
        }

        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing the goal structure of a cognitive agent after biographical import. \
                Check whether goals are connected to entities, whether decomposition hierarchies exist, \
                whether enables/blocks edges are present, and whether horizons and statuses are set. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
