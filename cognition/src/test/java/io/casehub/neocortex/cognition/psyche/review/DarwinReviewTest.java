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

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DarwinReviewTest {

    private static final String TENANT = "tenant-darwin";
    private static final Instant EPOCH = Instant.parse("2026-01-01T00:00:00Z");

    private static final Path ENGRAM_PATH = resolveEngramPath();

    private static Path resolveEngramPath() {
        var fromRoot = Path.of("biographies/darwin/engram.json");
        if (Files.exists(fromRoot)) return fromRoot;
        var fromModule = Path.of("../biographies/darwin/engram.json");
        return Files.exists(fromModule) ? fromModule : fromRoot;
    }

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "darwin-actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void darwinEngramProducesQualityReport() throws Exception {
        assumeTrue(Files.exists(ENGRAM_PATH), "Darwin engram not found at " + ENGRAM_PATH);

        var clock = new SimulatedClock(EPOCH);
        InceptionReviewPipeline.StoreFactory factory = c -> {
            var mindMap = new InMemoryMindMapStore();
            mindMap.setIdSource(IdSource.sequence("node"));
            mindMap.setClock(c);
            var memory = new InMemoryMemoryStore(PRINCIPAL);
            memory.setIdSource(IdSource.sequence("mem"));
            memory.setClock(c);
            var caps = new InMemoryCapsEngine();
            return new InceptionReviewPipeline.Stores(mindMap, memory, caps);
        };

        var pipeline = InceptionReviewPipeline.builder()
                .clock(clock)
                .storeFactory(factory)
                .llmFunction((sys, usr) -> "[]")
                .patchFunction(EngramPatcher::apply)
                .build();

        var config = new ImportConfig(TENANT, "darwin-agent", "Charles Darwin", "darwin");
        try (var is = Files.newInputStream(ENGRAM_PATH)) {
            var result = pipeline.review(is, config);

            assertThat(result.finalReport().dimensions()).hasSize(8);
            assertThat(result.finalReport().crossCutting()).isNotNull();
            assertThat(result.connectome()).isNotNull();

            for (var grade : result.finalReport().dimensions()) {
                assertThat(grade.dimension()).isNotBlank();
                assertThat(grade.grade()).isNotNull();
            }
        }
    }
}
