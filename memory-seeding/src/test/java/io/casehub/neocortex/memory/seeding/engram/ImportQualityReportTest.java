package io.casehub.neocortex.memory.seeding.engram;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ImportQualityReportTest {

    @Test
    void emptyReportPasses() {
        var report = new ImportQualityReport();
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.PASS);
        assertThat(report.findings()).isEmpty();
    }

    @Test
    void warningDoesNotBlock() {
        var report = new ImportQualityReport();
        report.addFinding(new ImportQualityReport.Finding(
                "F001", FindingCategory.ENTITY_AMBIGUITY,
                ImportQualityReport.Severity.WARNING, "NodeImportPhase",
                "Near-duplicate: 'Hooker' and 'Joseph Dalton Hooker'",
                ImportQualityReport.Action.REPORTED,
                Map.of("score", 0.87)));
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.WARN);
    }

    @Test
    void criticalBlocks() {
        var report = new ImportQualityReport();
        report.addFinding(new ImportQualityReport.Finding(
                "F002", FindingCategory.DANGLING_EDGE,
                ImportQualityReport.Severity.CRITICAL, "EdgeImportPhase",
                "15% of edges dangle",
                ImportQualityReport.Action.REPORTED,
                Map.of("percentage", 15.0)));
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.BLOCK);
    }

    @Test
    void findingsByCategory() {
        var report = new ImportQualityReport();
        report.addFinding(new ImportQualityReport.Finding(
                "F001", FindingCategory.ENTITY_AMBIGUITY,
                ImportQualityReport.Severity.WARNING, "NodeImportPhase",
                "test", ImportQualityReport.Action.REPORTED, Map.of()));
        report.addFinding(new ImportQualityReport.Finding(
                "F002", FindingCategory.DANGLING_EDGE,
                ImportQualityReport.Severity.WARNING, "EdgeImportPhase",
                "test", ImportQualityReport.Action.REPORTED, Map.of()));
        assertThat(report.findingsByCategory(FindingCategory.ENTITY_AMBIGUITY)).hasSize(1);
    }

    @Test
    void toJsonContainsFormat() {
        var report = new ImportQualityReport();
        report.addFinding(new ImportQualityReport.Finding(
                "F001", FindingCategory.ENTITY_AMBIGUITY,
                ImportQualityReport.Severity.WARNING, "test",
                "test finding", ImportQualityReport.Action.REPORTED, Map.of()));
        String json = report.toJson();
        assertThat(json).contains("import-quality-report/v1");
        assertThat(json).contains("\"gate\"");
        assertThat(json).contains("\"findings\"");
        assertThat(json).contains("\"summary\"");
    }
}
