package io.casehub.neocortex.memory.seeding.engram;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static io.casehub.neocortex.memory.seeding.engram.EngramImporterTest.PRINCIPAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImportQualityGateTest {

    private static final String TENANT = "tenant-1";
    private ImportQualityReport report;

    @BeforeAll
    void importDarwinAndRunGate() throws IOException {
        var engramPath = resolveDarwinEngram();
        assumeTrue(Files.exists(engramPath), "Darwin engram not found");

        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();
        var importer = new EngramImporter(mindMap, memory, caps, registry);
        var config = new ImportConfig(TENANT, "darwin", "Charles Darwin", "darwin");

        try (var is = Files.newInputStream(engramPath)) {
            var result = importer.importEngram(is, config);
            report = result.qualityReport();
        }
    }

    @Test
    void darwinPassesGate() {
        assertThat(report.gate())
                .as("Darwin engram should not be blocked")
                .isNotEqualTo(ImportQualityReport.GateResult.BLOCK);
    }

    @Test
    void reportHasFindings() {
        assertThat(report.findings()).as("total findings").isNotEmpty();
    }

    @Test
    void detectsMergeCandidates() {
        var merges = report.findingsByCategory(FindingCategory.ENTITY_AMBIGUITY);
        assertThat(merges).as("should find merge candidates or near-duplicates").isNotEmpty();
    }

    @Test
    void reportProducesValidJson() {
        String json = report.toJson();
        assertThat(json).contains("import-quality-report/v1");
        assertThat(json).contains("\"gate\"");
        assertThat(json).contains("\"findings\"");
    }

    @Test
    void noFalseBlockers() {
        long criticals = report.findings().stream()
                .filter(f -> f.severity() == ImportQualityReport.Severity.CRITICAL)
                .count();
        assertThat(criticals).as("no false CRITICAL findings for Darwin").isZero();
    }

    @Test
    void printCalibrationReport() {
        System.out.println("\n=== Darwin Import Quality Gate — Calibration ===");
        System.out.printf("Gate: %s%n", report.gate());
        System.out.printf("Total findings: %d%n", report.findings().size());
        for (var cat : FindingCategory.values()) {
            var byCategory = report.findingsByCategory(cat);
            if (!byCategory.isEmpty()) {
                System.out.printf("  %s: %d%n", cat, byCategory.size());
            }
        }
        long autoFixed = report.findings().stream()
                .filter(f -> f.action() != ImportQualityReport.Action.REPORTED).count();
        System.out.printf("Auto-fixed: %d%n", autoFixed);
        System.out.println("=================================================\n");
    }

    private static Path resolveDarwinEngram() {
        var fromRoot = Path.of("biographies/darwin/engram.json");
        if (Files.exists(fromRoot)) return fromRoot;
        return Path.of("../biographies/darwin/engram.json");
    }
}
