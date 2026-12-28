package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.generation.Passage;

import java.util.ArrayList;
import java.util.List;

public class RelationshipBriefAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final String SYSTEM_PROMPT = """
            You are a cognitive model author generating a single relationship \
            annotation for a biographical subject. A relationship describes the \
            arc between two people — how it evolved, what drove it, what tensions \
            existed. Generate a valid BioML @relationship block with rich \
            psychological content.

            Include: target entity, type, description of the dynamic, and psych \
            block with felt, pattern, mechanism, contrast, trigger.

            Respond with valid BioML only — no markdown fences, no commentary.""";

    public static ContentBrief assemble(RelationshipSkeleton skeleton,
                                        String condensedEvents,
                                        String condensedInnerStates,
                                        String inventoryJson,
                                        List<Passage> passages) {
        JsonNode inventory = parseJson(inventoryJson);
        String nameA = lookupName(inventory, skeleton.entityA());
        String nameB = lookupName(inventory, skeleton.entityB());

        var sb = new StringBuilder();
        sb.append("Generate a BioML @relationship block\n\n");
        sb.append("**Between:** ").append(nameA).append(" (").append(skeleton.entityA())
                .append(") and ").append(nameB).append(" (").append(skeleton.entityB()).append(")\n");
        if (skeleton.type() != null) {
            sb.append("**Relationship type:** ").append(skeleton.type()).append("\n");
        }
        if (skeleton.arcDescription() != null) {
            sb.append("**Arc:** ").append(skeleton.arcDescription()).append("\n");
        }

        if (!skeleton.keyEventIds().isEmpty()) {
            sb.append("\n**Key interactions:**\n");
            for (String line : condensedEvents.split("\n")) {
                for (String eventId : skeleton.keyEventIds()) {
                    if (line.contains("event:" + eventId)) {
                        sb.append("- ").append(line.trim()).append("\n");
                    }
                }
            }
        }

        if (condensedInnerStates != null && !condensedInnerStates.isBlank()) {
            sb.append("\n**What each person brought to the relationship:**\n");
            for (String line : condensedInnerStates.split("\n")) {
                if (line.contains("holder:" + skeleton.entityA()) ||
                        line.contains("holder:" + skeleton.entityB())) {
                    sb.append("- ").append(line.trim()).append("\n");
                }
            }
        }

        List<String> names = List.of(nameA, nameB);
        List<String> aliases = new ArrayList<>();
        aliases.addAll(lookupAliases(inventory, skeleton.entityA()));
        aliases.addAll(lookupAliases(inventory, skeleton.entityB()));
        List<Passage> relevant = PassageRouter.forItem(passages, names, aliases);
        if (!relevant.isEmpty()) {
            sb.append("\n**Relevant source passages:**\n");
            for (Passage p : relevant) {
                sb.append("---\n").append(p.text()).append("\n");
            }
        }

        return new ContentBrief("relationship", SYSTEM_PROMPT, sb.toString());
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

    private static List<String> lookupAliases(JsonNode inventory, String id) {
        List<String> result = new ArrayList<>();
        for (JsonNode entity : inventory.path("entities")) {
            if (id.equals(entity.path("id").asText())) {
                for (JsonNode alias : entity.path("aliases")) result.add(alias.asText());
                break;
            }
        }
        return result;
    }
}
