package io.casehub.neocortex.memory.seeding.engram;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.JaroWinkler;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class ImportQualityGate {

    private ImportQualityGate() {}

    public static void analyze(MindMapStore mindMap, CaseMemoryStore memory,
                               String tenantId, Subject subject, ImportQualityReport report) {
        detectMergeCandidates(mindMap, tenantId, report);
        try {
            detectConnectivityGaps(mindMap, memory, tenantId, subject, report);
        } catch (SecurityException ignored) {}
        try {
            detectEvidenceGaps(memory, tenantId, subject, report);
        } catch (SecurityException ignored) {}
        detectSchemaGaps(mindMap, tenantId, report);
    }

    public static void collectGestationFindings(List<AttentionSignal> signals,
                                                ImportQualityReport report) {
        int count = 0;
        for (var signal : signals) {
            var mapped = mapSignalToFinding(signal, ++count);
            if (mapped != null) {report.addFinding(mapped);}
        }
    }

    public static void analyzeRichness(Map<String, String> dimensionGrades,
                                       ImportQualityReport report) {
        int count = 0;
        for (var entry : dimensionGrades.entrySet()) {
            count++;
            String grade = entry.getValue();
            if ("NONE".equals(grade) || "THIN".equals(grade)) {
                report.addFinding(new ImportQualityReport.Finding(
                        "GATE-RICH-" + count,
                        FindingCategory.SCHEMA_GAP,
                        ImportQualityReport.Severity.CRITICAL,
                        "ImportQualityGate",
                        "Dimensional richness " + grade + ": " + entry.getKey(),
                        ImportQualityReport.Action.REPORTED,
                        Map.of("dimension", entry.getKey(), "grade", grade)));
            } else if ("ADEQUATE".equals(grade)) {
                report.addFinding(new ImportQualityReport.Finding(
                        "GATE-RICH-" + count,
                        FindingCategory.SCHEMA_GAP,
                        ImportQualityReport.Severity.WARNING,
                        "ImportQualityGate",
                        "Dimensional richness ADEQUATE: " + entry.getKey(),
                        ImportQualityReport.Action.REPORTED,
                        Map.of("dimension", entry.getKey(), "grade", grade)));
            }
        }
    }

    private static ImportQualityReport.Finding mapSignalToFinding(AttentionSignal signal, int seq) {
        return switch (signal.category()) {
            case MERGE_CANDIDATE -> new ImportQualityReport.Finding(
                    "GEST-MERGE-" + seq,
                    FindingCategory.ENTITY_AMBIGUITY,
                    ImportQualityReport.Severity.WARNING,
                    "Gestation:MergeDetection",
                    "Gestation merge candidate: " + signal.sourceName(),
                    ImportQualityReport.Action.REPORTED,
                    Map.of("node", signal.sourceName(),
                           "significance", signal.significance(),
                           "reason", signal.reason()));
            case DECAY_DETECTED -> new ImportQualityReport.Finding(
                    "GEST-DECAY-" + seq,
                    FindingCategory.EVIDENCE_GAP,
                    ImportQualityReport.Severity.INFO,
                    "Gestation:GoalPrioritization",
                    "Decay detected: " + signal.sourceName(),
                    ImportQualityReport.Action.REPORTED,
                    Map.of("node", signal.sourceName(),
                           "significance", signal.significance(),
                           "reason", signal.reason()));
            case THOUGHT_RECURRENCE -> new ImportQualityReport.Finding(
                    "GEST-RECUR-" + seq,
                    FindingCategory.EVIDENCE_GAP,
                    ImportQualityReport.Severity.INFO,
                    "Gestation:RecurringThought",
                    "Recurring thought pattern: " + signal.sourceName(),
                    ImportQualityReport.Action.REPORTED,
                    Map.of("node", signal.sourceName(),
                           "significance", signal.significance(),
                           "reason", signal.reason()));
            default -> null;
        };
    }


    private static void detectMergeCandidates(MindMapStore mindMap, String tenantId,
                                               ImportQualityReport report) {
        var nodes = mindMap.search(MindMapQuery.of(tenantId, 100_000));
        var byPrefix = new HashMap<String, List<MindMapNode>>();
        for (var node : nodes) {
            String key = node.name().length() >= 3
                    ? node.name().substring(0, 3).toLowerCase()
                    : node.name().toLowerCase();
            byPrefix.computeIfAbsent(key, k -> new ArrayList<>()).add(node);
        }

        int findingCount = report.findings().size();
        for (var bucket : byPrefix.values()) {
            for (int i = 0; i < bucket.size(); i++) {
                for (int j = i + 1; j < bucket.size(); j++) {
                    var a = bucket.get(i);
                    var b = bucket.get(j);
                    if (a.subgraphType() != null && b.subgraphType() != null
                            && !a.subgraphType().equals(b.subgraphType())) continue;

                    double jw = JaroWinkler.similarity(a.name().toLowerCase(), b.name().toLowerCase());
                    if (jw < 0.85) continue;

                    var neighborsA = new HashSet<String>();
                    mindMap.neighbors(a.id(), tenantId).forEach(e ->
                            neighborsA.add(e.sourceNodeId().equals(a.id()) ? e.targetNodeId() : e.sourceNodeId()));
                    var neighborsB = new HashSet<String>();
                    mindMap.neighbors(b.id(), tenantId).forEach(e ->
                            neighborsB.add(e.sourceNodeId().equals(b.id()) ? e.targetNodeId() : e.sourceNodeId()));

                    var shared = new HashSet<>(neighborsA);
                    shared.retainAll(neighborsB);
                    var union = new HashSet<>(neighborsA);
                    union.addAll(neighborsB);
                    double jaccard = union.isEmpty() ? 0 : (double) shared.size() / union.size();
                    double combined = 0.6 * jw + 0.4 * jaccard;

                    if (jw < 0.95 && shared.size() < 2
                            && (!neighborsA.isEmpty() || !neighborsB.isEmpty())) {
                        combined = Math.min(combined, 0.89);
                    }

                    if (combined >= 0.7) {
                        findingCount++;
                        report.addFinding(new ImportQualityReport.Finding(
                                "GATE-MERGE-" + findingCount,
                                FindingCategory.ENTITY_AMBIGUITY,
                                combined >= 0.9
                                        ? ImportQualityReport.Severity.INFO
                                        : ImportQualityReport.Severity.WARNING,
                                "ImportQualityGate",
                                combined >= 0.9
                                        ? "Auto-merge candidate (score >= 0.9): '" + a.name() + "' and '" + b.name() + "'"
                                        : "Merge candidate: '" + a.name() + "' and '" + b.name() + "'",
                                ImportQualityReport.Action.REPORTED,
                                Map.of("nodeA", a.name(), "nodeB", b.name(),
                                        "jw", jw, "jaccard", jaccard, "combined", combined)));
                    }
                }
            }
        }
    }

    private static void detectConnectivityGaps(MindMapStore mindMap, CaseMemoryStore memory,
                                                String tenantId, Subject subject, ImportQualityReport report) {
        var nodes = mindMap.search(MindMapQuery.of(tenantId, 100_000));
        for (var node : nodes) {
            int degree = 0;
            for (var ignored : mindMap.neighbors(node.id(), tenantId)) degree++;
            if (degree > 1) continue;

            var mentions = memory.query(
                    MemoryQuery.forSubject(subject,
                            new MemoryDomain("experience"), tenantId)
                            .withQuestion(node.name()).withLimit(10));
            if (mentions.size() >= 3) {
                report.addFinding(new ImportQualityReport.Finding(
                        "GATE-CONN-" + report.findings().size(),
                        FindingCategory.CONNECTIVITY_GAP,
                        ImportQualityReport.Severity.WARNING,
                        "ImportQualityGate",
                        "Under-connected: '" + node.name() + "' (degree " + degree
                                + ", " + mentions.size() + " memory mentions)",
                        ImportQualityReport.Action.REPORTED,
                        Map.of("node", node.name(), "degree", degree,
                                "memoryMentions", mentions.size())));
            }
        }
    }

    private static void detectEvidenceGaps(CaseMemoryStore memory, String tenantId,
                                            Subject subject, ImportQualityReport report) {
        var subjectCounts = new HashMap<String, Integer>();
        var experiences = memory.query(
                MemoryQuery.forSubject(subject,
                        new MemoryDomain("experience"), tenantId).withLimit(10_000));
        for (var mem : experiences) {
            var related = mem.attributes().get(ExperienceAttributeKeys.RELATED_ENTITIES);
            if (related != null) {
                for (var entity : related.split(",")) {
                    String name = ExperienceAttributeKeys.stripEntityType(entity.trim());
                    if (!name.isEmpty()) {
                        subjectCounts.merge(name, 1, Integer::sum);
                    }
                }
            }
        }
        for (var entry : subjectCounts.entrySet()) {
            if (entry.getValue() == 1) {
                report.addFinding(new ImportQualityReport.Finding(
                        "GATE-EVID-" + report.findings().size(),
                        FindingCategory.EVIDENCE_GAP,
                        ImportQualityReport.Severity.WARNING,
                        "ImportQualityGate",
                        "Single evidence: '" + entry.getKey() + "' mentioned in only 1 memory",
                        ImportQualityReport.Action.REPORTED,
                        Map.of("entity", entry.getKey(), "count", 1)));
            }
        }
    }

    private static void detectSchemaGaps(MindMapStore mindMap, String tenantId,
                                          ImportQualityReport report) {
        var nodes = mindMap.search(MindMapQuery.of(tenantId, 100_000));
        var typeNodes = new HashMap<String, List<MindMapNode>>();
        for (var node : nodes) {
            if (node.subgraphType() != null) {
                typeNodes.computeIfAbsent(node.subgraphType(), k -> new ArrayList<>()).add(node);
            }
        }
        for (var entry : typeNodes.entrySet()) {
            var nodesOfType = entry.getValue();
            if (nodesOfType.size() < 5) continue;
            var propCounts = new HashMap<String, Integer>();
            for (var node : nodesOfType) {
                for (var key : node.properties().keySet()) {
                    propCounts.merge(key, 1, Integer::sum);
                }
            }
            double threshold = nodesOfType.size() * 0.6;
            for (var propEntry : propCounts.entrySet()) {
                if (propEntry.getValue() >= threshold) {
                    int missing = 0;
                    for (var node : nodesOfType) {
                        if (!node.properties().containsKey(propEntry.getKey())) missing++;
                    }
                    if (missing > 0 && missing < nodesOfType.size()) {
                        report.addFinding(new ImportQualityReport.Finding(
                                "GATE-SCHEMA-" + report.findings().size(),
                                FindingCategory.SCHEMA_GAP,
                                ImportQualityReport.Severity.INFO,
                                "ImportQualityGate",
                                missing + " " + entry.getKey() + " nodes missing '"
                                        + propEntry.getKey() + "' (present in "
                                        + propEntry.getValue() + "/" + nodesOfType.size() + ")",
                                ImportQualityReport.Action.REPORTED,
                                Map.of("type", entry.getKey(),
                                        "property", propEntry.getKey(),
                                        "missing", missing,
                                        "total", nodesOfType.size())));
                    }
                }
            }
        }
    }
}
