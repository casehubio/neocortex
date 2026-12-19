package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.cognition.psyche.review.DimensionGrade;
import io.casehub.neocortex.cognition.psyche.review.Finding;
import io.casehub.neocortex.cognition.psyche.review.FindingParser;
import io.casehub.neocortex.cognition.psyche.review.ReviewDocument;

import java.util.List;

public final class CrossCuttingDimension {

    public String name() { return "cross-cutting"; }

    public ReviewDocument extract(List<DimensionGrade> grades) {
        var sb = new StringBuilder("# Cross-Cutting Analysis\n\n");
        sb.append("Review the following dimension summaries for inter-dimension consistency.\n\n");

        for (var grade : grades) {
            sb.append("## ").append(grade.dimension())
                    .append(" [").append(grade.grade()).append("]\n");
            sb.append(grade.summary()).append("\n");
            for (var f : grade.findings()) {
                sb.append("- [").append(f.severity()).append("] ")
                        .append(f.description()).append("\n");
            }
            sb.append("\n");
        }

        return new ReviewDocument(name(), sb.toString());
    }

    public String systemPrompt() {
        return """
                You are performing a cross-cutting analysis of a cognitive agent's store state. \
                You have summaries from 8 individual review dimensions. Check for inter-dimension \
                inconsistencies:
                - CAPS ↔ Affect: Do behavioural attractors match the emotional history?
                - Goals ↔ Personality: Do motivational drives align with disposition?
                - Relationships ↔ Affect: Do relational patterns correlate with emotional patterns?
                - Memory ↔ Graph: Are rich graph regions backed by memories and vice versa?
                Cross-cutting contradictions are serious — mark them as CRITICAL severity. \
                Return findings as a JSON array.""";
    }

    public List<Finding> parse(String llmResponse) {
        return FindingParser.parse(llmResponse, name());
    }
}
