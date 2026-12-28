package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.generation.Passage;

import java.util.List;

public class ReflectionBriefAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final String SYSTEM_PROMPT = """
            You are a cognitive model author generating a single reflection \
            for a biographical subject. A reflection is a meta-observation — \
            a pattern the subject noticed across multiple experiences. Generate \
            a valid BioML @reflection block with rich content describing the \
            pattern, what experiences revealed it, and how it shaped the subject.

            Include: content (the pattern or strategy learned), holder, \
            evidence-weight, and optional @period sub-blocks.

            Respond with valid BioML only — no markdown fences, no commentary.""";

    public static ContentBrief assemble(ReflectionSkeleton skeleton,
                                        String condensedEvents,
                                        String condensedInnerStates,
                                        String inventoryJson,
                                        List<Passage> passages) {
        JsonNode inventory = parseJson(inventoryJson);
        String subjectId = inventory.path("subject").asText();
        String subjectName = lookupName(inventory, subjectId);

        var sb = new StringBuilder();
        sb.append("Generate a BioML @reflection block for: ").append(skeleton.id()).append("\n\n");
        sb.append("**Pattern:** ").append(skeleton.patternDescription()).append("\n");
        sb.append("**Subject:** ").append(subjectName).append("\n");

        if (!skeleton.relatedEventIds().isEmpty()) {
            sb.append("\n**Events that exhibit this pattern:**\n");
            for (String line : condensedEvents.split("\n")) {
                for (String eventId : skeleton.relatedEventIds()) {
                    if (line.contains("event:" + eventId)) {
                        sb.append("- ").append(line.trim()).append("\n");
                    }
                }
            }
        }

        if (!skeleton.relatedInnerStateIds().isEmpty()) {
            sb.append("\n**Related inner states:**\n");
            for (String line : condensedInnerStates.split("\n")) {
                for (String stateId : skeleton.relatedInnerStateIds()) {
                    if (line.contains(":" + stateId)) {
                        sb.append("- ").append(line.trim()).append("\n");
                    }
                }
            }
        }

        return new ContentBrief("reflection", SYSTEM_PROMPT, sb.toString());
    }

    private static JsonNode parseJson(String json) {
        try { return MAPPER.readTree(json); }
        catch (Exception e) { throw new RuntimeException("Failed to parse JSON", e); }
    }

    private static String lookupName(JsonNode inventory, String id) {
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) return entity.path("name").asText();
        }
        return id;
    }
}
