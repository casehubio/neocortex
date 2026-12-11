package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.mindmap.JaroWinkler;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.util.HashSet;
import java.util.Map;

final class GoalNearMissPhase {

    private GoalNearMissPhase() {}

    static void execute(JsonNode root, MindMapStore store, String tenantId, ImportContext ctx) {
        JsonNode goalDedup = root.get("goal_dedup");
        if (goalDedup == null) {
            JsonNode stats = root.get("stats");
            if (stats != null) goalDedup = stats.get("goal_dedup");
        }
        if (goalDedup == null) return;

        JsonNode nearMisses = goalDedup.get("near_misses");
        if (nearMisses == null || !nearMisses.isArray()) return;

        int count = 0;
        for (JsonNode nm : nearMisses) {
            String nameA = nm.path("a").asText(null);
            String nameB = nm.path("b").asText(null);
            if (nameA == null || nameB == null) continue;
            String idA = ctx.getNodeId(nameA);
            String idB = ctx.getNodeId(nameB);
            if (idA == null || idB == null) continue;

            double jw = nm.has("jw_score") ? nm.get("jw_score").asDouble() : JaroWinkler.similarity(nameA.toLowerCase(), nameB.toLowerCase());

            var neighborsA = new HashSet<String>();
            store.neighbors(idA, tenantId).forEach(e ->
                    neighborsA.add(e.sourceNodeId().equals(idA) ? e.targetNodeId() : e.sourceNodeId()));
            var neighborsB = new HashSet<String>();
            store.neighbors(idB, tenantId).forEach(e ->
                    neighborsB.add(e.sourceNodeId().equals(idB) ? e.targetNodeId() : e.sourceNodeId()));

            var shared = new HashSet<>(neighborsA);
            shared.retainAll(neighborsB);
            var union = new HashSet<>(neighborsA);
            union.addAll(neighborsB);
            double jaccard = union.isEmpty() ? 0 : (double) shared.size() / union.size();
            double combined = 0.6 * jw + 0.4 * jaccard;

            count++;
            if (combined >= 0.9) {
                boolean merged = false;
                String mergeError = null;
                try {
                    if (store.capabilities().contains(io.casehub.neocortex.mindmap.MindMapCapability.MERGE)) {
                        store.mergeNodes(idA, idB, tenantId);
                        merged = true;
                    }
                } catch (Exception e) {
                    mergeError = e.getMessage();
                }
                ctx.qualityReport().addFinding(new ImportQualityReport.Finding(
                        "GOAL-NM-" + count,
                        FindingCategory.GOAL_DEDUP,
                        merged ? ImportQualityReport.Severity.INFO : ImportQualityReport.Severity.WARNING,
                        "GoalNearMissPhase",
                        merged
                                ? "Goal auto-merged: '" + nameA + "' and '" + nameB + "' (combined " + String.format("%.3f", combined) + ")"
                                : "Goal merge candidate: '" + nameA + "' and '" + nameB + "' (combined " + String.format("%.3f", combined) + ")"
                                        + (mergeError != null ? " [merge failed: " + mergeError + "]" : ""),
                        merged ? ImportQualityReport.Action.MERGED : ImportQualityReport.Action.REPORTED,
                        Map.of("goalA", nameA, "goalB", nameB,
                                "jw", jw, "jaccard", jaccard, "combined", combined)));
            } else if (combined >= 0.7) {
                ctx.qualityReport().addFinding(new ImportQualityReport.Finding(
                        "GOAL-NM-" + count,
                        FindingCategory.GOAL_DEDUP,
                        ImportQualityReport.Severity.WARNING,
                        "GoalNearMissPhase",
                        "Goal near-miss: '" + nameA + "' and '" + nameB + "' (combined " + String.format("%.3f", combined) + ")",
                        ImportQualityReport.Action.REPORTED,
                        Map.of("goalA", nameA, "goalB", nameB,
                                "jw", jw, "jaccard", jaccard, "combined", combined)));
            }
        }
    }
}
