package io.casehub.neocortex.cognition.world.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public final class FindingParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FindingParser() {}

    public static List<Finding> parse(String json, String dimension) {
        try {
            JsonNode tree = MAPPER.readTree(json);
            if (!tree.isArray()) {
                return List.of();
            }
            var results = new ArrayList<Finding>();
            for (JsonNode node : tree) {
                Severity severity;
                try {
                    severity = Severity.valueOf(node.path("severity").asText("MINOR"));
                } catch (IllegalArgumentException e) {
                    severity = Severity.MINOR;
                }
                String description = node.path("description").asText("");
                var entities = new ArrayList<String>();
                node.path("affectedEntities").forEach(e -> entities.add(e.asText()));
                String fix = node.path("suggestedFix").isNull()
                        ? null : node.path("suggestedFix").asText();
                results.add(new Finding(dimension, severity, description,
                        List.copyOf(entities), fix));
            }
            return List.copyOf(results);
        } catch (Exception e) {
            return List.of();
        }
    }
}
