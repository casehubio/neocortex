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

class InlineValidationTest {

    private static final String TENANT = "tenant-1";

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
    void detectsDanglingEdges() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [{"name": "Darwin", "subgraph_type": "person"}],
                  "edges": [
                    {"source": "Darwin", "target": "Francis", "type": "father-of"},
                    {"source": "Darwin", "target": "Emma", "type": "married-to"}
                  ],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        var danglingFindings = result.qualityReport().findingsByCategory(FindingCategory.DANGLING_EDGE);
        var warnings = danglingFindings.stream()
                .filter(f -> f.severity() == ImportQualityReport.Severity.WARNING).toList();
        assertThat(warnings).as("should detect edges to unknown entities").hasSize(2);
    }

    @Test
    void detectsNearDuplicateMemories() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [],
                  "edges": [],
                  "memories": [
                    {"text": "Darwin sailed on the HMS Beagle to explore South America", "domain": "experience"},
                    {"text": "Darwin sailed on the HMS Beagle to explore South America.", "domain": "experience"}
                  ]
                }
                """;
        var result = importEngram(engram);
        var dupeFindings = result.qualityReport().findingsByCategory(FindingCategory.DUPLICATE_MEMORY);
        assertThat(dupeFindings).as("should detect near-duplicate memories").isNotEmpty();
    }

    @Test
    void criticalWhenHighDanglingPercentage() {
        var sb = new StringBuilder();
        sb.append("{\"format\":\"cognitive-workbench-corpus/v2\",\"nodes\":[{\"name\":\"A\",\"subgraph_type\":\"person\"}],\"edges\":[");
        for (int i = 0; i < 20; i++) {
            if (i > 0) sb.append(",");
            sb.append("{\"source\":\"A\",\"target\":\"Unknown").append(i).append("\",\"type\":\"knows\"}");
        }
        sb.append("],\"memories\":[]}");

        var result = importEngram(sb.toString());
        assertThat(result.qualityReport().gate())
                .as("high dangling percentage should block")
                .isEqualTo(ImportQualityReport.GateResult.BLOCK);
    }

    @Test
    void noFindingsForValidEdges() {
        String engram = """
                {
                  "format": "cognitive-workbench-corpus/v2",
                  "nodes": [
                    {"name": "Darwin", "subgraph_type": "person"},
                    {"name": "Emma", "subgraph_type": "person"}
                  ],
                  "edges": [
                    {"source": "Darwin", "target": "Emma", "type": "married-to"}
                  ],
                  "memories": []
                }
                """;
        var result = importEngram(engram);
        assertThat(result.qualityReport().findingsByCategory(FindingCategory.DANGLING_EDGE))
                .as("valid edges should not trigger findings")
                .isEmpty();
    }
}
