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

    @Test
    void collectGestationFindings_mapsMergeCandidate() {
        var report = new ImportQualityReport();
        var signals = java.util.List.of(
                new io.casehub.neocortex.mindmap.AttentionSignal(
                        "agent-1", "tenant-1",
                        io.casehub.neocortex.mindmap.SignalCategory.MERGE_CANDIDATE,
                        "node-1", "Hooker", 0.85, "JW 0.87, Jaccard 0.3"));
        ImportQualityGate.collectGestationFindings(signals, report);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().get(0).category()).isEqualTo(FindingCategory.ENTITY_AMBIGUITY);
        assertThat(report.findings().get(0).phase()).startsWith("Gestation:");
    }

    @Test
    void collectGestationFindings_ignoresIrrelevantSignals() {
        var report = new ImportQualityReport();
        var signals = java.util.List.of(
                new io.casehub.neocortex.mindmap.AttentionSignal(
                        "agent-1", "tenant-1",
                        io.casehub.neocortex.mindmap.SignalCategory.GOAL_RECOGNIZED,
                        "node-1", "Some goal", 0.5, "new goal found"));
        ImportQualityGate.collectGestationFindings(signals, report);
        assertThat(report.findings()).isEmpty();
    }

    @Test
    void analyzeRichness_thinDimensionBlocksGate() {
        var report = new ImportQualityReport();
        ImportQualityGate.analyzeRichness(
                java.util.Map.of("affect", "RICH", "sub_thoughts", "THIN"),
                report);
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.BLOCK);
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().get(0).severity()).isEqualTo(ImportQualityReport.Severity.CRITICAL);
    }

    @Test
    void analyzeRichness_adequateDimensionWarns() {
        var report = new ImportQualityReport();
        ImportQualityGate.analyzeRichness(
                java.util.Map.of("affect", "RICH", "habituation", "ADEQUATE"),
                report);
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.WARN);
    }

    @Test
    void analyzeRichness_allRichNoop() {
        var report = new ImportQualityReport();
        ImportQualityGate.analyzeRichness(
                java.util.Map.of("affect", "RICH", "sub_thoughts", "RICH"),
                report);
        assertThat(report.gate()).isEqualTo(ImportQualityReport.GateResult.PASS);
        assertThat(report.findings()).isEmpty();
    }
}
