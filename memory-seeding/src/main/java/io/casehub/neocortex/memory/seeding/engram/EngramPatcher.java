package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public final class EngramPatcher {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Set<String> SOURCE_ONLY_FIELDS = Set.of(
            "source_passages", "source_passage", "source_start", "source_end",
            "justification", "pad_justification", "drive_justification",
            "confidence_justification", "extraction_method", "extraction_pass",
            "extraction_phase", "enrichment_version", "enrichment_timestamp"
    );

    private EngramPatcher() {}

    public static String apply(String originalEngram, String patches) {
        try {
            ObjectNode original = (ObjectNode) MAPPER.readTree(originalEngram);
            JsonNode patch = MAPPER.readTree(patches);

            if (patch.has("nodes")) {
                mergeArrayByKey(original, patch, "nodes", "name");
            }
            if (patch.has("edges")) {
                mergeEdges(original, patch);
            }
            if (patch.has("memories")) {
                mergeArrayByKey(original, patch, "memories", "text");
            }
            if (patch.has("entity_enrichments") && patch.get("entity_enrichments").isObject()) {
                mergeObject(original, patch, "entity_enrichments");
            }
            if (patch.has("personality_profile") && patch.get("personality_profile").isObject()) {
                mergeObject(original, patch, "personality_profile");
            }
            if (patch.has("trajectories") && patch.get("trajectories").isObject()) {
                mergeObject(original, patch, "trajectories");
            }

            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(original);
        } catch (Exception e) {
            throw new RuntimeException("Failed to apply engram patches", e);
        }
    }

    private static void mergeArrayByKey(ObjectNode original, JsonNode patch,
                                         String arrayField, String keyField) {
        ArrayNode origArray = original.has(arrayField) && original.get(arrayField).isArray()
                ? (ArrayNode) original.get(arrayField) : original.putArray(arrayField);
        JsonNode patchArray = patch.get(arrayField);
        if (!patchArray.isArray()) return;

        for (JsonNode patchItem : patchArray) {
            String key = patchItem.path(keyField).asText(null);
            if (key == null) continue;

            int existingIndex = findByKey(origArray, keyField, key);
            if (existingIndex >= 0) {
                ObjectNode existing = (ObjectNode) origArray.get(existingIndex);
                mergeNode(existing, (ObjectNode) patchItem);
            } else {
                origArray.add(patchItem.deepCopy());
            }
        }
    }

    private static void mergeEdges(ObjectNode original, JsonNode patch) {
        ArrayNode origEdges = original.has("edges") && original.get("edges").isArray()
                ? (ArrayNode) original.get("edges") : original.putArray("edges");
        JsonNode patchEdges = patch.get("edges");
        if (!patchEdges.isArray()) return;

        Set<String> existingKeys = new HashSet<>();
        for (JsonNode e : origEdges) {
            existingKeys.add(edgeKey(e));
        }

        for (JsonNode patchEdge : patchEdges) {
            String key = edgeKey(patchEdge);
            if (!existingKeys.contains(key)) {
                origEdges.add(patchEdge.deepCopy());
                existingKeys.add(key);
            }
        }
    }

    private static String edgeKey(JsonNode edge) {
        return edge.path("source").asText() + "|" +
               edge.path("target").asText() + "|" +
               edge.path("type").asText();
    }

    private static void mergeObject(ObjectNode original, JsonNode patch, String field) {
        ObjectNode origObj = original.has(field) && original.get(field).isObject()
                ? (ObjectNode) original.get(field) : original.putObject(field);
        ObjectNode patchObj = (ObjectNode) patch.get(field);

        Iterator<String> fieldNames = patchObj.fieldNames();
        while (fieldNames.hasNext()) {
            String name = fieldNames.next();
            origObj.set(name, patchObj.get(name).deepCopy());
        }
    }

    private static void mergeNode(ObjectNode existing, ObjectNode patch) {
        Iterator<String> fieldNames = patch.fieldNames();
        while (fieldNames.hasNext()) {
            String field = fieldNames.next();
            if (!SOURCE_ONLY_FIELDS.contains(field) || !existing.has(field)) {
                existing.set(field, patch.get(field).deepCopy());
            }
        }
    }

    private static int findByKey(ArrayNode array, String keyField, String keyValue) {
        for (int i = 0; i < array.size(); i++) {
            if (keyValue.equals(array.get(i).path(keyField).asText(null))) {
                return i;
            }
        }
        return -1;
    }
}
