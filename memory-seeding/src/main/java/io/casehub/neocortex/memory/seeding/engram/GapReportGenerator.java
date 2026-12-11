package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public final class GapReportGenerator {

    private GapReportGenerator() {}

    public static String generate(ImportQualityReport report, String subject) {
        var gaps = new ArrayList<Map<String, Object>>();
        var actionCounts = new HashMap<String, Integer>();

        for (var finding : report.findings()) {
            if (finding.action() == ImportQualityReport.Action.REPORTED) {
                String gapAction = mapToGapAction(finding.category());
                actionCounts.merge(gapAction, 1, Integer::sum);
                gaps.add(Map.of(
                        "type", finding.category().name().toLowerCase(),
                        "description", finding.description(),
                        "action", gapAction,
                        "phase", finding.phase()));
            }
        }

        try {
            return new ObjectMapper()
                    .enable(SerializationFeature.INDENT_OUTPUT)
                    .writeValueAsString(Map.of(
                            "format", "gap-report/v1",
                            "subject", subject,
                            "generated_at", Instant.now().toString(),
                            "gaps", gaps,
                            "summary", Map.of(
                                    "total", gaps.size(),
                                    "by_action", actionCounts)));
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate gap report", e);
        }
    }

    private static String mapToGapAction(FindingCategory category) {
        return switch (category) {
            case ENTITY_AMBIGUITY -> "clarify";
            case PROPERTY_GAP, SCHEMA_GAP -> "search";
            case CONNECTIVITY_GAP -> "re_extract";
            case EVIDENCE_GAP -> "re_extract";
            case DANGLING_EDGE -> "clarify";
            case DUPLICATE_MEMORY -> "merge";
            case TEMPORAL_CONTRADICTION -> "clarify";
            case GOAL_DEDUP -> "merge";
        };
    }
}
