package io.casehub.neocortex.cognition.inspection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InspectionFindingTest {

    @Test
    void findingCarriesQuestionAndContext() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE,
                InspectionSeverity.MEDIUM,
                "Node 'Unknown Person' has no edges",
                List.of("node-1"),
                "Who is Unknown Person? What is their relationship to the subject?",
                Map.of("entityName", "Unknown Person", "subgraphType", "person"));

        assertThat(finding.category()).isEqualTo(FindingCategory.ORPHANED_NODE);
        assertThat(finding.severity()).isEqualTo(InspectionSeverity.MEDIUM);
        assertThat(finding.question()).contains("Unknown Person");
        assertThat(finding.context()).containsEntry("entityName", "Unknown Person");
    }

    @Test
    void categorySummaryAggregatesSeverities() {
        var summary = new CategorySummary(
                FindingCategory.NOISE_NODE, 5,
                Map.of(InspectionSeverity.LOW, 3, InspectionSeverity.INFO, 2));

        assertThat(summary.count()).isEqualTo(5);
        assertThat(summary.severityDistribution()).hasSize(2);
    }

    @Test
    void inspectionDeltaTracksChanges() {
        var prev = Map.of(FindingCategory.ORPHANED_NODE, 10);
        var curr = Map.of(FindingCategory.ORPHANED_NODE, 7);
        var delta = new InspectionDelta(prev, curr, Instant.parse("2026-01-01T00:00:00Z"));

        assertThat(delta.previousCounts().get(FindingCategory.ORPHANED_NODE)).isEqualTo(10);
        assertThat(delta.currentCounts().get(FindingCategory.ORPHANED_NODE)).isEqualTo(7);
    }

    @Test
    void inspectionReportAggregatesFindings() {
        var finding = new InspectionFinding(
                FindingCategory.KNOWLEDGE_GAP, InspectionSeverity.HIGH,
                "Missing properties", List.of("node-2"),
                "What do we know?", Map.of());
        var summary = new CategorySummary(
                FindingCategory.KNOWLEDGE_GAP, 1,
                Map.of(InspectionSeverity.HIGH, 1));
        var report = new InspectionReport(
                "tenant-1", Instant.now(),
                List.of(finding),
                Map.of(FindingCategory.KNOWLEDGE_GAP, summary),
                null);

        assertThat(report.findings()).hasSize(1);
        assertThat(report.summaries()).containsKey(FindingCategory.KNOWLEDGE_GAP);
        assertThat(report.delta()).isNull();
    }

    /** The names are stored as node properties and read back with {@code valueOf}, so none may be renamed or dropped. */
    @Test
    void everyStoredFindingCategoryNameStillResolves() {
        assertThat(FindingCategory.values()).extracting(Enum::name).containsExactlyInAnyOrder(
                "ORPHANED_NODE", "NOISE_NODE", "KNOWLEDGE_GAP", "UNRESOLVED_CONTRADICTION",
                "WEAK_EDGE", "CONFIDENCE_CLUSTERING", "MISSING_REFERENCE", "STRUCTURAL_ANOMALY",
                "THIN_INNER_LIFE", "MISSING_AFFECT", "PERIOD_SKEW", "COGNITIVE_TYPE_GAP");
    }
}
