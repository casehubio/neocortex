package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EngramPatcherTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void addsNewNodeToExistingNodes() throws Exception {
        var original = """
                {"nodes": [{"name": "Alice", "type": "person"}], "edges": [], "memories": []}
                """;
        var patch = """
                {"nodes": [{"name": "Bob", "type": "person"}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("nodes").size()).isEqualTo(2);
    }

    @Test
    void updatesExistingNodeByName() throws Exception {
        var original = """
                {"nodes": [{"name": "Alice", "type": "person", "confidence": 0.5}]}
                """;
        var patch = """
                {"nodes": [{"name": "Alice", "type": "person", "confidence": 0.9}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("nodes").get(0).path("confidence").asDouble()).isEqualTo(0.9);
    }

    @Test
    void preservesSourceOnlyFields() throws Exception {
        var original = """
                {"nodes": [{"name": "Alice", "type": "person", "source_passages": ["p1"]}],
                 "memories": [{"text": "memory", "source_passage": "ref1"}]}
                """;
        var patch = """
                {"nodes": [{"name": "Alice", "type": "person", "confidence": 0.9}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("nodes").get(0).has("source_passages")).isTrue();
        assertThat(tree.path("memories").get(0).path("source_passage").asText()).isEqualTo("ref1");
    }

    @Test
    void addsNewEdge() throws Exception {
        var original = """
                {"nodes": [], "edges": [{"source": "A", "target": "B", "type": "knows"}]}
                """;
        var patch = """
                {"edges": [{"source": "A", "target": "C", "type": "mentored"}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("edges").size()).isEqualTo(2);
    }

    @Test
    void doesNotDuplicateExistingEdge() throws Exception {
        var original = """
                {"edges": [{"source": "A", "target": "B", "type": "knows"}]}
                """;
        var patch = """
                {"edges": [{"source": "A", "target": "B", "type": "knows"}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("edges").size()).isEqualTo(1);
    }

    @Test
    void mergesEntityEnrichments() throws Exception {
        var original = """
                {"entity_enrichments": {"Alice": {"drive_baselines": {}}}}
                """;
        var patch = """
                {"entity_enrichments": {"Bob": {"caps_patterns": []}}}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("entity_enrichments").has("Alice")).isTrue();
        assertThat(tree.path("entity_enrichments").has("Bob")).isTrue();
    }

    @Test
    void addsNewMemory() throws Exception {
        var original = """
                {"memories": [{"text": "first memory", "domain": "experience"}]}
                """;
        var patch = """
                {"memories": [{"text": "second memory", "domain": "experience"}]}
                """;
        var result = EngramPatcher.apply(original, patch);
        var tree = MAPPER.readTree(result);
        assertThat(tree.path("memories").size()).isEqualTo(2);
    }
}
