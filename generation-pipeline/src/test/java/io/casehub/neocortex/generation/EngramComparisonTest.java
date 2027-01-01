package io.casehub.neocortex.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Automated engram comparison: Java vs Python pipeline, with regression detection.
 * Loads parity-thresholds.json for minimum values per dimension; the build breaks
 * on regression. Thresholds ratchet up as issues #1512–#1520 land.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EngramComparisonTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path PROJECT_ROOT = Path.of("").toAbsolutePath().getParent();

    private JsonNode javaRoot;
    private JsonNode pythonRoot;
    private JsonNode thresholds;

    private Map<String, Integer> javaNodesBySubgraph;
    private Map<String, Integer> pythonNodesBySubgraph;
    private Map<String, Integer> javaMemsByDomain;
    private Map<String, Integer> pythonMemsByDomain;

    @BeforeAll
    void load() throws IOException {
        Path javaPath = Path.of("target/engram-java-pipeline.json");
        Path pythonPath = PROJECT_ROOT.resolve("biographies/darwin/engram.json");

        assumeTrue(Files.exists(javaPath),
                "Java engram not found — run DarwinJavaPipelineTest first");
        assumeTrue(Files.exists(pythonPath),
                "Python engram not found");

        javaRoot = MAPPER.readTree(Files.readString(javaPath));
        pythonRoot = MAPPER.readTree(Files.readString(pythonPath));

        try (var is = getClass().getResourceAsStream("/parity-thresholds.json")) {
            thresholds = MAPPER.readTree(is);
        }

        javaNodesBySubgraph = countByField(javaRoot.get("nodes"), "subgraph_type");
        pythonNodesBySubgraph = countByField(pythonRoot.get("nodes"), "subgraph_type");
        javaMemsByDomain = countByField(javaRoot.get("memories"), "domain");
        pythonMemsByDomain = countByField(pythonRoot.get("memories"), "domain");
    }

    private static Map<String, Integer> countByField(JsonNode array, String field) {
        var counts = new LinkedHashMap<String, Integer>();
        if (array == null || !array.isArray()) return counts;
        for (JsonNode item : array) {
            String value = item.path(field).asText("unknown");
            counts.merge(value, 1, Integer::sum);
        }
        return counts;
    }

    private static int arraySize(JsonNode root, String key) {
        JsonNode arr = root.get(key);
        return arr != null && arr.isArray() ? arr.size() : 0;
    }

    @Nested
    class NodeThresholds {
        @Test
        void totalNodes() {
            assertThat(arraySize(javaRoot, "nodes"))
                    .as("Java total nodes")
                    .isGreaterThanOrEqualTo(thresholds.at("/nodes/total").asInt());
        }

        @Test
        void nodesBySubgraph() {
            JsonNode t = thresholds.get("nodes");
            var fields = t.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                if ("total".equals(entry.getKey())) continue;
                int threshold = entry.getValue().asInt();
                int actual = javaNodesBySubgraph.getOrDefault(entry.getKey(), 0);
                assertThat(actual)
                        .as("Java %s nodes", entry.getKey())
                        .isGreaterThanOrEqualTo(threshold);
            }
        }
    }

    @Nested
    class EdgeThresholds {
        @Test
        void totalEdges() {
            assertThat(arraySize(javaRoot, "edges"))
                    .as("Java total edges")
                    .isGreaterThanOrEqualTo(thresholds.at("/edges/total").asInt());
        }
    }

    @Nested
    class MemoryThresholds {
        @Test
        void totalMemories() {
            assertThat(arraySize(javaRoot, "memories"))
                    .as("Java total memories")
                    .isGreaterThanOrEqualTo(thresholds.at("/memories/total").asInt());
        }

        @Test
        void memoriesByDomain() {
            JsonNode t = thresholds.get("memories");
            var fields = t.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                if ("total".equals(entry.getKey())) continue;
                int threshold = entry.getValue().asInt();
                int actual = javaMemsByDomain.getOrDefault(entry.getKey(), 0);
                assertThat(actual)
                        .as("Java %s memories", entry.getKey())
                        .isGreaterThanOrEqualTo(threshold);
            }
        }
    }

    @Nested
    class PersonalityThresholds {
        @Test
        void personalityPresent() {
            JsonNode profile = javaRoot.get("personality_profile");
            assertThat(profile).as("personality_profile section").isNotNull();
            if (thresholds.at("/personality/requireDisposition").asBoolean()) {
                assertThat(profile.has("disposition"))
                        .as("disposition present").isTrue();
            }
            if (thresholds.at("/personality/requireFrameworks").asBoolean()) {
                assertThat(profile.has("frameworks"))
                        .as("frameworks present").isTrue();
            }
        }
    }

    @Nested
    class ParityVsPython {
        @Test
        void nodeParity() {
            int java = arraySize(javaRoot, "nodes");
            int python = arraySize(pythonRoot, "nodes");
            double parity = python > 0 ? 100.0 * java / python : 100.0;
            assertThat(parity)
                    .as("node parity vs Python (%.0f%%)", parity)
                    .isGreaterThanOrEqualTo(thresholds.at("/parity/nodes").asDouble());
        }

        @Test
        void memoryParity() {
            int java = arraySize(javaRoot, "memories");
            int python = arraySize(pythonRoot, "memories");
            double parity = python > 0 ? 100.0 * java / python : 100.0;
            assertThat(parity)
                    .as("memory parity vs Python (%.0f%%)", parity)
                    .isGreaterThanOrEqualTo(thresholds.at("/parity/memories").asDouble());
        }

        @Test
        void edgeParity() {
            int java = arraySize(javaRoot, "edges");
            int python = arraySize(pythonRoot, "edges");
            double parity = python > 0 ? 100.0 * java / python : 100.0;
            assertThat(parity)
                    .as("edge parity vs Python (%.0f%%)", parity)
                    .isGreaterThanOrEqualTo(thresholds.at("/parity/edges").asDouble());
        }
    }

    @Test
    void writeParityReport() throws IOException {
        ObjectNode report = MAPPER.createObjectNode();

        addDimension(report, "nodes", arraySize(javaRoot, "nodes"),
                arraySize(pythonRoot, "nodes"), thresholds.at("/nodes/total").asInt());
        addDimension(report, "edges", arraySize(javaRoot, "edges"),
                arraySize(pythonRoot, "edges"), thresholds.at("/edges/total").asInt());
        addDimension(report, "memories", arraySize(javaRoot, "memories"),
                arraySize(pythonRoot, "memories"), thresholds.at("/memories/total").asInt());

        ObjectNode subgraphs = MAPPER.createObjectNode();
        for (String type : javaNodesBySubgraph.keySet()) {
            int java = javaNodesBySubgraph.getOrDefault(type, 0);
            int python = pythonNodesBySubgraph.getOrDefault(type, 0);
            int threshold = thresholds.at("/nodes/" + type).isMissingNode()
                    ? 0 : thresholds.at("/nodes/" + type).asInt();
            addDimension(subgraphs, type, java, python, threshold);
        }
        report.set("nodes_by_subgraph", subgraphs);

        ObjectNode domains = MAPPER.createObjectNode();
        for (String domain : javaMemsByDomain.keySet()) {
            int java = javaMemsByDomain.getOrDefault(domain, 0);
            int python = pythonMemsByDomain.getOrDefault(domain, 0);
            int threshold = thresholds.at("/memories/" + domain).isMissingNode()
                    ? 0 : thresholds.at("/memories/" + domain).asInt();
            addDimension(domains, domain, java, python, threshold);
        }
        report.set("memories_by_domain", domains);

        Path out = Path.of("target/parity-report.json");
        Files.writeString(out, MAPPER.writerWithDefaultPrettyPrinter()
                .writeValueAsString(report));

        assertThat(out).exists();
    }

    private static void addDimension(ObjectNode parent, String name,
                                      int java, int python, int threshold) {
        ObjectNode dim = parent.putObject(name);
        dim.put("java", java);
        dim.put("python", python);
        dim.put("parity_pct", python > 0 ? Math.round(100.0 * java / python) : 100);
        dim.put("threshold", threshold);
        dim.put("pass", java >= threshold);
    }
}
