package io.casehub.neocortex.cognition.psyche.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class FindingParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Logger LOG = Logger.getLogger(FindingParser.class.getName());

    private FindingParser() {}

    public static List<Finding> parse(String json, String dimension) {
        JsonNode tree;
        try {
            tree = MAPPER.readTree(json);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to parse findings JSON for dimension " + dimension, e);
            return List.of();
        }
        if (!tree.isArray()) {
            return List.of();
        }
        var results = new ArrayList<Finding>();
        for (JsonNode node : tree) {
            try {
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
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Skipping malformed finding in dimension " + dimension, e);
            }
        }
        return List.copyOf(results);
    }
}
