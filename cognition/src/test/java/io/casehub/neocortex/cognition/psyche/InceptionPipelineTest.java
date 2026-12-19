package io.casehub.neocortex.cognition.psyche;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class InceptionPipelineTest {

    private static final String MINIMAL_ENGRAM = """
            {
              "nodes": [
                {"name": "Alice", "type": "person", "pad": {"pleasure": 0.3, "arousal": 0.1, "dominance": 0.5}},
                {"name": "Learn painting", "type": "goal"}
              ],
              "edges": [
                {"source": "Alice", "target": "Learn painting", "type": "pursues"}
              ],
              "memories": [
                  {"text": "Alice started painting at age 10", "domain": "experience",
                   "event_type": "observation", "subject": "alice",
                   "pad": {"pleasure": 0.6, "arousal": 0.3, "dominance": 0.4},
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

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return "test-tenant"; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void inceptProducesValidConnectome() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(principal);
        var caps = new InMemoryCapsEngine();
        var registry = new CognitiveDefaultsRegistry();

        var pipeline = InceptionPipeline.builder()
                .mindMapStore(mindMap)
                .memoryStore(memory)
                .capsEngine(caps)
                .cognitiveDefaults(registry)
                .build();

        var config = new ImportConfig("test-tenant", "alice-agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.incept(input, config);

        assertNotNull(result.connectome());
        assertNotNull(result.connectome().metadata());
        assertTrue(result.connectome().metadata().isIncepted());
        assertEquals(0, result.connectome().metadata().tick());
        assertNotNull(result.connectome().metadata().sha());
        assertEquals(result.connectome().metadata().sha(), result.connectome().metadata().inceptionSha());

        assertTrue(result.importResult().nodes() > 0);
        assertTrue(result.importResult().memories() > 0);

        assertEquals(3, result.processing().consolidationPhasesRun());
    }
}
