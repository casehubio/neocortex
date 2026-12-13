package io.casehub.neocortex.cognition.inspection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RemediationResultTest {

    @Test
    void resultCarriesOutcomeAndCounts() {
        var finding = new InspectionFinding(
                FindingCategory.ORPHANED_NODE,
                InspectionSeverity.MEDIUM,
                "Node 'Unknown' has no edges",
                List.of("node-1"),
                "Who is Unknown?",
                Map.of("entityName", "Unknown"));
        var result = new RemediationResult(
                finding, RemediationOutcome.RESOLVED, 1, 2, "Added 2 relationships");

        assertThat(result.finding().category()).isEqualTo(FindingCategory.ORPHANED_NODE);
        assertThat(result.outcome()).isEqualTo(RemediationOutcome.RESOLVED);
        assertThat(result.appliedEntities()).isEqualTo(1);
        assertThat(result.appliedRelationships()).isEqualTo(2);
        assertThat(result.reason()).contains("relationships");
    }

    @Test
    void reportAggregatesOutcomes() {
        var finding1 = new InspectionFinding(
                FindingCategory.ORPHANED_NODE, InspectionSeverity.MEDIUM,
                "orphan", List.of("n1"), "question?", Map.of());
        var finding2 = new InspectionFinding(
                FindingCategory.KNOWLEDGE_GAP, InspectionSeverity.HIGH,
                "gap", List.of("n2"), "question?", Map.of());
        var r1 = new RemediationResult(finding1, RemediationOutcome.RESOLVED, 0, 1, "ok");
        var r2 = new RemediationResult(finding2, RemediationOutcome.UNRESOLVABLE, 0, 0, "unknown");
        var summary = Map.of(
                RemediationOutcome.RESOLVED, 1,
                RemediationOutcome.UNRESOLVABLE, 1);
        var report = new RemediationReport("tenant-1", Instant.now(), List.of(r1, r2), summary);

        assertThat(report.results()).hasSize(2);
        assertThat(report.outcomeSummary()).containsEntry(RemediationOutcome.RESOLVED, 1);
        assertThat(report.outcomeSummary()).containsEntry(RemediationOutcome.UNRESOLVABLE, 1);
    }

    @Test
    void allFourOutcomesExist() {
        assertThat(RemediationOutcome.values()).hasSize(4);
        assertThat(RemediationOutcome.valueOf("RESOLVED")).isNotNull();
        assertThat(RemediationOutcome.valueOf("PARTIALLY_RESOLVED")).isNotNull();
        assertThat(RemediationOutcome.valueOf("UNRESOLVABLE")).isNotNull();
        assertThat(RemediationOutcome.valueOf("REMOVAL_RECOMMENDED")).isNotNull();
    }
}
