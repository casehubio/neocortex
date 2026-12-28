package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.generation.Passage;

import java.util.List;
import java.util.stream.Collectors;

public class InnerStateBriefAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final String SYSTEM_PROMPT = """
            You are a cognitive model author generating a single psychological \
            annotation for a biographical subject. You receive a brief describing \
            one internal state (goal, belief, or fear) and its context. Generate \
            a valid BioML block for this item with rich psychological content.

            Include: content description, holder, confidence, evidence-weight, \
            sources, and @period sub-blocks showing temporal evolution where \
            applicable. Each @period sub-block should include psych annotations \
            (felt, pattern, mechanism) showing how this internal state manifested \
            in that period.

            Respond with valid BioML only — no markdown fences, no commentary.""";

    public static ContentBrief assemble(InnerStateSkeleton skeleton,
                                        String condensedEvents,
                                        String inventoryJson,
                                        List<Passage> passages) {
        JsonNode inventory = parseJson(inventoryJson);
        String holderName = lookupName(inventory, skeleton.holder());

        var sb = new StringBuilder();
        sb.append("Generate a BioML @").append(skeleton.type())
                .append(" block for: ").append(skeleton.id()).append("\n\n");
        sb.append("**What this is:** ").append(skeleton.content()).append("\n");
        sb.append("**Holder:** ").append(holderName)
                .append(" (").append(skeleton.holder()).append(")\n");
        sb.append("**Scope:** ").append(skeleton.scope() != null ? skeleton.scope() : "life").append("\n");

        if (!skeleton.relatedEventIds().isEmpty()) {
            sb.append("\n**Related events from this person's life:**\n");
            for (String line : condensedEvents.split("\n")) {
                for (String eventId : skeleton.relatedEventIds()) {
                    if (line.contains("event:" + eventId)) {
                        sb.append("- ").append(line.trim()).append("\n");
                    }
                }
            }
        }

        List<String> entityNames = List.of(holderName);
        List<String> aliases = lookupAliases(inventory, skeleton.holder());
        List<Passage> relevant = PassageRouter.forItem(passages, entityNames, aliases);
        if (!relevant.isEmpty()) {
            sb.append("\n**Relevant source passages:**\n");
            for (Passage p : relevant) {
                sb.append("---\n").append(p.text()).append("\n");
            }
        }

        return new ContentBrief(skeleton.type(), SYSTEM_PROMPT, sb.toString());
    }

    private static JsonNode parseJson(String json) {
        try { return MAPPER.readTree(json); }
        catch (Exception e) { throw new RuntimeException("Failed to parse JSON", e); }
    }

    private static String lookupName(JsonNode inventory, String id) {
        if (id == null) return "unknown";
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) return entity.path("name").asText();
        }
        return id;
    }

    private static List<String> lookupAliases(JsonNode inventory, String id) {
        if (id == null) return List.of();
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) {
                return java.util.stream.StreamSupport.stream(
                        entity.path("aliases").spliterator(), false)
                        .map(JsonNode::asText).toList();
            }
        }
        return List.of();
    }
}
