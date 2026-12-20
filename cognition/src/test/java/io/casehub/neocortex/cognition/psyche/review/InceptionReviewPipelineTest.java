package io.casehub.neocortex.cognition.psyche.review;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.EngramPatcher;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InceptionReviewPipelineTest {

    private static final String TENANT = "test-tenant";
    private static final Instant EPOCH = Instant.parse("2026-01-01T00:00:00Z");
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
                 "event_type": "observation", "subject": "alice", "confidence": 0.8}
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

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    private InceptionReviewPipeline.StoreFactory testStoreFactory() {
        return clock -> {
            var mindMap = new InMemoryMindMapStore();
            mindMap.setIdSource(IdSource.sequence("node"));
            if (clock instanceof SimulatedClock) mindMap.setClock(clock);
            var memory = new InMemoryMemoryStore(PRINCIPAL);
            memory.setIdSource(IdSource.sequence("mem"));
            if (clock instanceof SimulatedClock) memory.setClock(clock);
            var caps = new InMemoryCapsEngine();
            return new InceptionReviewPipeline.Stores(mindMap, memory, caps);
        };
    }

    @Test
    void reviewProducesQualityReportWhenAllDimensionsPass() {
        var pipeline = InceptionReviewPipeline.builder()
                .clock(new SimulatedClock(EPOCH))
                .storeFactory(testStoreFactory())
                .llmFunction((systemPrompt, userMessage) -> "[]")
                .patchFunction(EngramPatcher::apply)
                .build();

        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.review(input, config);

        assertThat(result.finalReport()).isNotNull();
        assertThat(result.finalReport().gate().passed()).isTrue();
        assertThat(result.finalReport().dimensions()).hasSize(8);
        assertThat(result.finalReport().crossCutting()).isNotNull();
        assertThat(result.connectome()).isNotNull();
        assertThat(result.iterationsRun()).isEqualTo(1);
    }

    @Test
    void reviewIteratesWhenGateFails() {
        var callCount = new int[]{0};
        var pipeline = InceptionReviewPipeline.builder()
                .clock(new SimulatedClock(EPOCH))
                .storeFactory(testStoreFactory())
                .llmFunction((systemPrompt, userMessage) -> {
                    callCount[0]++;
                    if (callCount[0] <= 9) {
                        return """
                                [{"severity": "CRITICAL", "description": "Missing edges",
                                  "affectedEntities": ["Alice"], "suggestedFix": "Add more edges"}]
                                """;
                    }
                    return "[]";
                })
                .patchFunction(EngramPatcher::apply)
                .build();

        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.review(input, config);

        assertThat(result.iterationsRun()).isEqualTo(2);
        assertThat(result.iterationHistory()).hasSize(2);
    }

    @Test
    void reviewCapsAtMaxIterations() {
        var pipeline = InceptionReviewPipeline.builder()
                .clock(new SimulatedClock(EPOCH))
                .storeFactory(testStoreFactory())
                .llmFunction((systemPrompt, userMessage) -> """
                        [{"severity": "CRITICAL", "description": "Always broken",
                          "affectedEntities": [], "suggestedFix": null}]
                        """)
                .patchFunction(EngramPatcher::apply)
                .build();

        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.review(input, config);

        assertThat(result.iterationsRun()).isEqualTo(2);
        assertThat(result.finalReport().gate().passed()).isFalse();
        assertThat(result.connectome()).isNull();
    }

    @Test
    void reviewReportsAllEightDimensions() {
        var pipeline = InceptionReviewPipeline.builder()
                .clock(new SimulatedClock(EPOCH))
                .storeFactory(testStoreFactory())
                .llmFunction((systemPrompt, userMessage) -> "[]")
                .patchFunction(EngramPatcher::apply)
                .build();

        var config = new ImportConfig(TENANT, "agent", "Alice", "alice");
        var input = new ByteArrayInputStream(MINIMAL_ENGRAM.getBytes(StandardCharsets.UTF_8));

        var result = pipeline.review(input, config);
        var names = result.finalReport().dimensions().stream()
                .map(DimensionGrade::dimension).toList();

        assertThat(names).containsExactly(
                "graph-structure", "entity-richness", "memory-coverage", "caps-coherence",
                "affect-trajectory", "goal-structure", "relationship-web", "temporal-coherence");
    }
}
