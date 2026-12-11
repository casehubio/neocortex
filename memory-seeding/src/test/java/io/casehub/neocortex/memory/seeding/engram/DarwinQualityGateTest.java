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
class DarwinQualityGateTest {

    private static final String TENANT = "tenant-1";
    private ImportQualityReport report;
    private String gapReportJson;

    @BeforeAll
    void importAndAnalyze() throws IOException {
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

        gapReportJson = GapReportGenerator.generate(report, "Charles Darwin");
    }

    @Test
    void gateIsNotBlock() {
        assertThat(report.gate()).isNotEqualTo(ImportQualityReport.GateResult.BLOCK);
    }

    @Test
    void reportHasFindings() {
        assertThat(report.findings()).as("total findings").isNotEmpty();
    }

    @Test
    void gapReportIsValidJson() {
        assertThat(gapReportJson).contains("gap-report/v1");
        assertThat(gapReportJson).contains("Charles Darwin");
    }

    @Test
    void gapReportContainsActionableGaps() {
        assertThat(gapReportJson).contains("\"action\"");
        assertThat(gapReportJson).contains("\"type\"");
    }

    @Test
    void noFalseBlockers() {
        long criticals = report.findings().stream()
                .filter(f -> f.severity() == ImportQualityReport.Severity.CRITICAL)
                .count();
        assertThat(criticals).as("no false CRITICAL findings for Darwin").isZero();
    }

    @Test
    void goalNearMissesDetected() {
        var goalFindings = report.findingsByCategory(FindingCategory.GOAL_DEDUP);
        assertThat(goalFindings).as("should detect goal near-misses from engram").isNotEmpty();
        for (var f : goalFindings) {
            assertThat(f.phase()).isEqualTo("GoalNearMissPhase");
        }
    }


    @Test
    void gapReportSummaryCountsMatchFindings() {
        long reported = report.findings().stream()
                .filter(f -> f.action() == ImportQualityReport.Action.REPORTED)
                .count();
        assertThat(gapReportJson).contains("\"total\" : " + reported);
    }

    @Test
    void printFullCalibrationReport() {
        System.out.println("\n=== Darwin Quality Gate — Full Calibration ===");
        System.out.printf("Gate: %s%n", report.gate());
        System.out.printf("Total findings: %d%n", report.findings().size());
        for (var cat : FindingCategory.values()) {
            var byCategory = report.findingsByCategory(cat);
            if (!byCategory.isEmpty()) {
                System.out.printf("  %s: %d%n", cat, byCategory.size());
                for (var f : byCategory.stream().limit(3).toList()) {
                    System.out.printf("    - %s [%s] %s%n", f.id(), f.action(), f.description());
                }
                if (byCategory.size() > 3) {
                    System.out.printf("    ... and %d more%n", byCategory.size() - 3);
                }
            }
        }
        long autoFixed = report.findings().stream()
                .filter(f -> f.action() != ImportQualityReport.Action.REPORTED).count();
        System.out.printf("Auto-fixed: %d%n", autoFixed);
        System.out.printf("Gaps for feedback: %d%n",
                report.findings().stream().filter(f -> f.action() == ImportQualityReport.Action.REPORTED).count());
        System.out.println("================================================\n");
    }

    private static Path resolveDarwinEngram() {
        var fromRoot = Path.of("biographies/darwin/engram.json");
        if (Files.exists(fromRoot)) return fromRoot;
        return Path.of("../biographies/darwin/engram.json");
    }
}
