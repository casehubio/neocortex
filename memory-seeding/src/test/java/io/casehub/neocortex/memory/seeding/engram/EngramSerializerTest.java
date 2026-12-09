package io.casehub.neocortex.memory.seeding.engram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EngramSerializerTest {

    private static final String TENANT = "test-tenant";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    private static final String MINIMAL_ENGRAM = """
            {
              "nodes": [
                {"name": "Alice", "type": "person",
                 "pad": {"pleasure": 0.3, "arousal": 0.1, "dominance": 0.5}},
                {"name": "Learn painting", "type": "goal"}
              ],
              "edges": [
                {"source": "Alice", "target": "Learn painting", "type": "pursues"}
              ],
              "memories": [
                {"text": "Alice started painting at age 10", "domain": "experience",
                 "event_type": "observation", "subject": "alice",
                 "confidence": 0.8}
              ],
              "entity_enrichments": {},
              "personality_profile": {
                "disposition": {"conscientiousness": "high", "risk_appetite": "low",
                                "social_orientation": "cooperative", "conflict_mode": "compromising",
                                "autonomy": "semi-autonomous", "rule_following": "principled"}
              },
              "trajectories": {}
            }
            """;

    @Test
    void roundTripPreservesNodes() throws Exception {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();
        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");

        var importer = new EngramImporter(mindMap, memory, caps, registry);
        importer.importEngram(
                new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8)), config);

        String serialized = EngramSerializer.serialize(mindMap, memory, caps, registry,
                TENANT, "Alice");

        JsonNode result = MAPPER.readTree(serialized);

        assertThat(result.path("nodes").size()).isGreaterThanOrEqualTo(2);
        assertThat(result.has("edges")).isTrue();
        assertThat(result.has("memories")).isTrue();
    }

    @Test
    void serializedEngramCanBeReimported() throws Exception {
        var mindMap1 = new InMemoryMindMapStore();
        var memory1 = new InMemoryMemoryStore(PRINCIPAL);
        var caps1 = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();
        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");

        var importer1 = new EngramImporter(mindMap1, memory1, caps1, registry);
        var result1 = importer1.importEngram(
                new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8)), config);

        String serialized = EngramSerializer.serialize(mindMap1, memory1, caps1, registry,
                TENANT, "Alice");

        var mindMap2 = new InMemoryMindMapStore();
        var memory2 = new InMemoryMemoryStore(PRINCIPAL);
        var caps2 = new InMemoryCapsEngine();
        var importer2 = new EngramImporter(mindMap2, memory2, caps2, registry);
        var result2 = importer2.importEngram(
                new ByteArrayInputStream(serialized.getBytes(StandardCharsets.UTF_8)), config);

        assertThat(result2.nodes()).isGreaterThan(0);
        assertThat(result2.memories()).isGreaterThan(0);
    }

    @Test
    void serializerProducesValidJson() throws Exception {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();
        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");

        var importer = new EngramImporter(mindMap, memory, caps, registry);
        importer.importEngram(
                new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8)), config);

        String serialized = EngramSerializer.serialize(mindMap, memory, caps, registry,
                TENANT, "Alice");

        JsonNode tree = MAPPER.readTree(serialized);
        assertThat(tree.path("format").asText()).isEqualTo("engram-v1");
        assertThat(tree.path("subject").asText()).isEqualTo("Alice");
        assertThat(tree.has("entity_enrichments")).isTrue();
        assertThat(tree.has("personality_profile")).isTrue();
        assertThat(tree.has("trajectories")).isTrue();
    }
}
