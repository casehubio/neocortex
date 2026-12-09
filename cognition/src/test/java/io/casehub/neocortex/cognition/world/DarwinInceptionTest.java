package io.casehub.neocortex.cognition.world;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.memory.seeding.engram.ImportConfig;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DarwinInceptionTest {

    private static final Instant EPOCH = Instant.parse("2026-01-01T00:00:00Z");
    private static final String TENANT = "tenant-darwin";
    private static final String AGENT = "darwin-agent";
    private static final ImportConfig CONFIG = new ImportConfig(TENANT, AGENT, "Charles Darwin", "darwin");

    private static final CurrentPrincipal PRINCIPAL = new CurrentPrincipal() {
        @Override public String actorId() { return "darwin-actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    private static final Path ENGRAM_PATH = resolveEngramPath();

    private static Path resolveEngramPath() {
        var fromRoot = Path.of("biographies/darwin/engram.json");
        if (Files.exists(fromRoot)) return fromRoot;
        var fromModule = Path.of("../biographies/darwin/engram.json");
        return Files.exists(fromModule) ? fromModule : fromRoot;
    }

    private InceptionResult result;

    private InceptionPipeline buildPipeline(InMemoryMindMapStore mindMap,
                                             InMemoryMemoryStore memory,
                                             InMemoryCapsEngine caps) {
        var clock = new SimulatedClock(EPOCH);
        mindMap.setIdSource(IdSource.sequence("node"));
        mindMap.setClock(clock);
        memory.setIdSource(IdSource.sequence("mem"));
        memory.setClock(clock);

        return InceptionPipeline.builder()
                .mindMapStore(mindMap)
                .memoryStore(memory)
                .capsEngine(caps)
                .cognitiveDefaults(new CognitiveDefaultsRegistry())
                .clock(clock)
                .build();
    }

    @BeforeAll
    void importDarwin() throws IOException {
        assumeTrue(Files.exists(ENGRAM_PATH), "Darwin engram not found at " + ENGRAM_PATH);

        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(PRINCIPAL);
        var caps = new InMemoryCapsEngine();
        var pipeline = buildPipeline(mindMap, memory, caps);

        try (var is = Files.newInputStream(ENGRAM_PATH)) {
            result = pipeline.incept(is, CONFIG);
        }
    }

    @Test
    void producesValidInceptedConnectome() {
        assertThat(result.connectome().metadata().isIncepted()).isTrue();
        assertThat(result.connectome().metadata().tick()).isZero();
        assertThat(result.connectome().metadata().sha()).isNotNull();
        assertThat(result.connectome().metadata().inceptionSha())
                .isEqualTo(result.connectome().metadata().sha());
    }

    @Test
    void importCountsMatchExpected() {
        assertThat(result.importResult().nodes()).isGreaterThan(100);
        assertThat(result.importResult().memories()).isGreaterThan(200);
    }

    @Test
    void consolidationProducesResults() {
        assertThat(result.processing().consolidationPhasesRun()).isEqualTo(3);
    }

    @Test
    void restoreProducesIdenticalCanonicalOutput() {
        String json = ConnectomeWriter.write(result.connectome());
        Connectome restored = ConnectomeWriter.read(json);

        assertThat(restored.metadata().sha())
                .isEqualTo(result.connectome().metadata().sha());

        String originalCanonical = WorldJson.canonical(result.connectome().snapshot());
        String restoredCanonical = WorldJson.canonical(restored.snapshot());
        assertThat(restoredCanonical).isEqualTo(originalCanonical);
    }

    @Test
    void connectomeIncludesAllStoreState() {
        var snapshot = result.connectome().snapshot();
        assertThat(snapshot.components()).containsKey("mindmap");
        assertThat(snapshot.components()).containsKey("memory");
        assertThat(snapshot.components()).containsKey("caps");
    }

    @Test
    @org.junit.jupiter.api.Disabled("FINDING: cross-run determinism requires systematic investigation of non-deterministic sources in core/orchestrator state")
    void twoRunsProduceIdenticalConnectomes() throws IOException {
        assumeTrue(Files.exists(ENGRAM_PATH), "Darwin engram not found at " + ENGRAM_PATH);

        var mindMap2 = new InMemoryMindMapStore();
        var memory2 = new InMemoryMemoryStore(PRINCIPAL);
        var caps2 = new InMemoryCapsEngine();
        var pipeline2 = buildPipeline(mindMap2, memory2, caps2);

        InceptionResult result2;
        try (var is = Files.newInputStream(ENGRAM_PATH)) {
            result2 = pipeline2.incept(is, CONFIG);
        }

        String canonical1 = WorldJson.canonical(result.connectome().snapshot());
        String canonical2 = WorldJson.canonical(result2.connectome().snapshot());
        assertThat(canonical2).isEqualTo(canonical1);
        assertThat(result2.connectome().metadata().sha())
                .isEqualTo(result.connectome().metadata().sha());
    }
}
