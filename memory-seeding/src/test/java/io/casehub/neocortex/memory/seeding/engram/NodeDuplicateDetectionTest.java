package io.casehub.neocortex.memory.seeding.engram;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static io.casehub.neocortex.memory.seeding.engram.EngramImporterTest.PRINCIPAL;
import static org.assertj.core.api.Assertions.assertThat;

class NodeDuplicateDetectionTest {

    private static final String TENANT = "test-tenant";

    private ImportResult importEngram(String json) {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();
        var importer = new EngramImporter(mindMap, memory, caps, registry);
        var config = new ImportConfig(TENANT, "test", "Test Subject", "test");
        return importer.importEngram(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), config);
    }

    @Test
    void detectsNearDuplicateNodeNames() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [
                    {"name": "Josiah Wedgwood", "subgraph_type": "person"},
                    {"name": "Josiah Wedgwoods", "subgraph_type": "person"}
                  ],
                  "edges": [],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        assertThat(result.qualityReport()).isNotNull();
        assertThat(result.qualityReport().findingsByCategory(FindingCategory.ENTITY_AMBIGUITY))
                .as("should detect near-duplicate node names")
                .isNotEmpty();
    }

    @Test
    void autoMergesHighConfidenceDuplicates() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [
                    {"name": "Charles Darwin", "subgraph_type": "person"},
                    {"name": "Charles Darwins", "subgraph_type": "person"}
                  ],
                  "edges": [],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        var findings = result.qualityReport().findingsByCategory(FindingCategory.ENTITY_AMBIGUITY);
        assertThat(findings).isNotEmpty();
        boolean hasAutoMerge = findings.stream()
                .anyMatch(f -> f.action() == ImportQualityReport.Action.MERGED);
        assertThat(hasAutoMerge).as("high-confidence duplicate should be auto-merged").isTrue();
    }

    @Test
    void noFindingsForDistinctNames() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [
                    {"name": "Charles Darwin", "subgraph_type": "person"},
                    {"name": "Emma Wedgwood", "subgraph_type": "person"}
                  ],
                  "edges": [],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        assertThat(result.qualityReport().findingsByCategory(FindingCategory.ENTITY_AMBIGUITY))
                .as("distinct names should not trigger findings")
                .isEmpty();
    }

    @Test
    void qualityReportAlwaysPresent() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [],
                  "edges": [],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        assertThat(result.qualityReport()).isNotNull();
        assertThat(result.qualityReport().gate()).isEqualTo(ImportQualityReport.GateResult.PASS);
    }
}
