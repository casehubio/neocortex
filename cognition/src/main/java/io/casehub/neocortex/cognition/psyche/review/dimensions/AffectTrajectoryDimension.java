package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;

import java.util.List;
import java.util.Map;

public final class AffectTrajectoryDimension implements ReviewDimension {

    @Override public String name() { return "affect-trajectory"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Affect Trajectory Review\n\n");

        var affectMemories = ctx.memory().scan(
                new MemoryScanRequest(ctx.tenantId(), "affect", null, null, 10000, null));
        sb.append("## Affect records: ").append(affectMemories.size()).append("\n");
        for (Memory mem : affectMemories) {
            Map<String, String> attrs = mem.attributes();
            sb.append("- P=").append(attrs.getOrDefault("pleasure", "?"))
                    .append(" A=").append(attrs.getOrDefault("arousal", "?"))
                    .append(" D=").append(attrs.getOrDefault("dominance", "?"))
                    .append(" | ").append(truncate(mem.text(), 80))
                    .append("\n");
        }

        var experienceMemories = ctx.memory().scan(
                new MemoryScanRequest(ctx.tenantId(), "experience", null, null, 10000, null));
        sb.append("\n## Experience records: ").append(experienceMemories.size()).append("\n");
        int withPad = 0;
        for (Memory mem : experienceMemories) {
            if (mem.pleasure() != null || mem.arousal() != null || mem.dominance() != null) {
                withPad++;
            }
        }
        sb.append("- With PAD values: ").append(withPad).append("\n");
        sb.append("- Without PAD: ").append(experienceMemories.size() - withPad).append("\n");

        return new ReviewDocument(name(), sb.toString());
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing the affect trajectory of a cognitive agent after biographical import. \
                Check whether the PAD (pleasure-arousal-dominance) trajectory is plausible given life events, \
                whether there are sudden unexplained jumps, flat regions that should have variation, \
                or contradictory affect near related events. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
