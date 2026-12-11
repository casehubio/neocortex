package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.JaroWinkler;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.util.HashMap;
import java.util.Map;

final class EdgeImportPhase {

    private EdgeImportPhase() {}

    static void execute(JsonNode edgesArray, MindMapStore store, String tenantId, ImportContext ctx) {
        if (edgesArray == null || !edgesArray.isArray()) {return;}
        int count    = 0;
        int dangling = 0;
        int resolved = 0;
        int total    = 0;
        for (JsonNode edge : edgesArray) {
            total++;
            String source = edge.get("source").asText().toLowerCase();
            String target = edge.get("target").asText().toLowerCase();
            String type   = edge.get("type").asText();

            String sourceId = ctx.getNodeId(source);
            String targetId = ctx.getNodeId(target);

            if (sourceId == null) {
                sourceId = fuzzyResolve(source, edge.get("source").asText(), ctx);
                if (sourceId != null) {resolved++;}
            }
            if (targetId == null) {
                targetId = fuzzyResolve(target, edge.get("target").asText(), ctx);
                if (targetId != null) {resolved++;}
            }

            if (sourceId == null || targetId == null) {
                String missing = sourceId == null ? edge.get("source").asText() : edge.get("target").asText();
                dangling++;
                ctx.qualityReport().addFinding(new ImportQualityReport.Finding(
                        "E-DANGLE-" + dangling,
                        FindingCategory.DANGLING_EDGE,
                        ImportQualityReport.Severity.WARNING,
                        "EdgeImportPhase",
                        "Dangling edge: '" + missing + "' not found (edge " + type + ")",
                        ImportQualityReport.Action.REPORTED,
                        Map.of("source", edge.get("source").asText(),
                               "target", edge.get("target").asText(),
                               "type", type,
                               "missing", missing)));
                continue;
            }

            var edgeInput = EdgeInput.of(sourceId, targetId, type);

            var edgeProps = buildEdgeProperties(edge);
            if (!edgeProps.isEmpty()) {
                edgeInput = edgeInput.withProperties(edgeProps);
            }
            String confOrigin = edge.path("confidence_origin").asText(null);
            if (confOrigin != null) {
                try {
                    edgeInput = edgeInput.withConfidence(
                            new Confidence(ConfidenceOrigin.valueOf(confOrigin), 0.8, null));
                } catch (Exception ignored) {}
            }

            store.addEdge(edgeInput, tenantId);
            ctx.addEdgeType(type);
            count++;
        }
        ctx.stats().edgeCount += count;
        if (total > 0 && dangling * 100 / total > 10) {
            ctx.qualityReport().addFinding(new ImportQualityReport.Finding(
                    "E-DANGLE-CRITICAL",
                    FindingCategory.DANGLING_EDGE,
                    ImportQualityReport.Severity.CRITICAL,
                    "EdgeImportPhase",
                    dangling + "/" + total + " edges (" + (dangling * 100 / total) + "%) dangle",
                    ImportQualityReport.Action.REPORTED,
                    Map.of("dangling", dangling, "total", total,
                           "percentage", dangling * 100 / total)));
        }
    }

    static Map<String, String> buildEdgeProperties(JsonNode edge) {
        var props = new HashMap<String, String>();
        if (edge.has("confidence_origin")) props.put("confidence-origin", edge.get("confidence_origin").asText());
        if (edge.has("validation_tier")) props.put("validation-tier", edge.get("validation_tier").asText());
        if (edge.has("source_passage")) props.put("source-passage", edge.get("source_passage").asText());
        return props;
    }

    private static String fuzzyResolve(String nameLower, String originalName, ImportContext ctx) {
        String bestMatch  = null;
        double bestScore  = 0;
        int    matchCount = 0;
        for (var entry : ctx.nodeIds().entrySet()) {
            double jw = JaroWinkler.similarity(nameLower, entry.getKey());
            if (jw >= 0.9) {
                matchCount++;
                if (jw > bestScore) {
                    bestScore = jw;
                    bestMatch = entry.getKey();
                }
            }
        }
        if (matchCount == 1 && bestMatch != null) {
            String resolvedId = ctx.getNodeId(bestMatch);
            ctx.putNodeId(originalName, resolvedId);
            ctx.qualityReport().addFinding(new ImportQualityReport.Finding(
                    "E-RESOLVE-" + ctx.qualityReport().findings().size(),
                    FindingCategory.DANGLING_EDGE,
                    ImportQualityReport.Severity.INFO,
                    "EdgeImportPhase",
                    "Auto-resolved: '" + originalName + "' → '" + bestMatch + "' (JW " + String.format("%.3f", bestScore) + ")",
                    ImportQualityReport.Action.RESOLVED,
                    Map.of("original", originalName, "resolved", bestMatch, "score", bestScore)));
            return resolvedId;
        }
        return null;
    }

}
