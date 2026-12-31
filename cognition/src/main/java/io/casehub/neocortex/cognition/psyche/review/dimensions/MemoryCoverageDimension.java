package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDimension;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class MemoryCoverageDimension implements ReviewDimension {

    private static final String[] DOMAINS = {"experience", "relationship", "reflection", "affect", "mood", "trajectory"};

    @Override public String name() { return "memory-coverage"; }

    @Override
    public ReviewDocument extract(StoreContext ctx) {
        var sb = new StringBuilder("# Memory Coverage Review\n\n");

        sb.append("## Memories by domain\n");
        for (String domain : DOMAINS) {
            var memories = ctx.memory().scan(new MemoryScanRequest(ctx.tenantId(), domain, null, null, 10000, null));
            sb.append("- ").append(domain).append(": ").append(memories.size()).append("\n");
        }

        var allMemories = ctx.memory().scan(new MemoryScanRequest(ctx.tenantId(), null, null, null, 10000, null));
        Set<String> memorisedSubjects = new LinkedHashSet<>();
        Set<String> mentionedEntities = new LinkedHashSet<>();
        for (Memory mem : allMemories) {
            if (mem.subject() != null) memorisedSubjects.add(mem.subject().id().toLowerCase());
            String mentioned = mem.attributes().get(ExperienceAttributeKeys.MENTIONED_ENTITIES);
            if (mentioned != null) {
                for (String e : mentioned.split(",")) {
                    mentionedEntities.add(e.trim().toLowerCase());
                }
            }
        }

        var personNodes = ctx.mindMap().search(MindMapQuery.of(ctx.tenantId(), 10000));
        sb.append("\n## Entity-memory coverage\n");
        for (var node : personNodes) {
            if (!SubgraphTypes.PERSON.equals(node.subgraphType())) continue;
            String nameLower = node.name().toLowerCase();
            boolean hasMemories = memorisedSubjects.contains(nameLower)
                    || mentionedEntities.contains(nameLower)
                    || memorisedSubjects.stream().anyMatch(s -> s.contains(nameLower) || nameLower.contains(s));
            sb.append("- ").append(node.name())
                    .append(hasMemories ? " ✓" : " [NO MEMORIES]")
                    .append("\n");
        }

        sb.append("\nTotal memories: ").append(allMemories.size()).append("\n");
        return new ReviewDocument(name(), sb.toString());
    }

    @Override
    public String systemPrompt() {
        return """
                You are reviewing memory coverage in a cognitive store after biographical import. \
                Identify: key entities without experience memories, domains with thin representation, \
                missing formative memories, and low memory-to-entity coverage ratios. \
                Return findings as a JSON array.""";
    }

    @Override
    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
