package io.casehub.neocortex.generation.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public class DiscoveryParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static List<EventSkeleton> parseEvents(String json) {
        JsonNode arr = parseArray(json);
        List<EventSkeleton> results = new ArrayList<>();
        for (JsonNode node : arr) {
            String id = requireField(node, "id");
            String desc = requireField(node, "description");
            List<String> participants = stringList(node, "participants");
            results.add(new EventSkeleton(id, desc,
                    nullableText(node, "when"),
                    nullableText(node, "where"),
                    participants,
                    node.path("confidence").asText(null)));
        }
        return results;
    }

    public static List<InnerStateSkeleton> parseInnerStates(String json) {
        JsonNode arr = parseArray(json);
        List<InnerStateSkeleton> results = new ArrayList<>();
        for (JsonNode node : arr) {
            String id = requireField(node, "id");
            String type = requireField(node, "type");
            results.add(new InnerStateSkeleton(id, type,
                    nullableText(node, "content"),
                    nullableText(node, "holder"),
                    nullableText(node, "scope"),
                    nullableText(node, "periodRef"),
                    stringList(node, "relatedEventIds")));
        }
        return results;
    }

    public static List<ReflectionSkeleton> parseReflections(String json) {
        JsonNode arr = parseArray(json);
        List<ReflectionSkeleton> results = new ArrayList<>();
        for (JsonNode node : arr) {
            String id = requireField(node, "id");
            results.add(new ReflectionSkeleton(id,
                    nullableText(node, "patternDescription"),
                    stringList(node, "relatedEventIds"),
                    stringList(node, "relatedInnerStateIds")));
        }
        return results;
    }

    public static List<RelationshipSkeleton> parseRelationships(String json) {
        JsonNode arr = parseArray(json);
        List<RelationshipSkeleton> results = new ArrayList<>();
        for (JsonNode node : arr) {
            String entityA = requireField(node, "entityA");
            String entityB = requireField(node, "entityB");
            results.add(new RelationshipSkeleton(entityA, entityB,
                    nullableText(node, "type"),
                    stringList(node, "keyEventIds"),
                    nullableText(node, "arcDescription")));
        }
        return results;
    }

    private static JsonNode parseArray(String json) {
        try {
            JsonNode node = MAPPER.readTree(json);
            if (!node.isArray()) throw new DiscoveryParseException("Expected JSON array");
            return node;
        } catch (DiscoveryParseException e) {
            throw e;
        } catch (Exception e) {
            throw new DiscoveryParseException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    private static String requireField(JsonNode node, String field) {
        if (!node.has(field) || node.get(field).isNull() || node.get(field).asText().isBlank()) {
            throw new DiscoveryParseException("Missing required field: " + field);
        }
        return node.get(field).asText();
    }

    private static String nullableText(JsonNode node, String field) {
        if (!node.has(field) || node.get(field).isNull()) return null;
        String text = node.get(field).asText();
        return text.isBlank() ? null : text;
    }

    private static List<String> stringList(JsonNode node, String field) {
        List<String> result = new ArrayList<>();
        for (JsonNode item : node.path(field)) {
            result.add(item.asText());
        }
        return result;
    }
}
