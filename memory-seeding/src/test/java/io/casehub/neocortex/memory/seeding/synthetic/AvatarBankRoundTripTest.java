package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.memory.MemoryStoreSnapshot;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapStoreSnapshot;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarBankRoundTripTest {

    private static final String TENANT = "avatar-tenant";

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "avatar-1"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void generateSnapshotRestoreProducesSameState() {
        var mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(principal);
        var caps = new InMemoryCapsEngine();
        var axes = new DispositionAxes("bold", "collaborative", "autonomous", "flexible", "compromising");
        var defaults = CognitiveDerivationEngine.derive(
                DescriptorView.of("avatar-1", axes, null, List.of()));
        var generator = new CognitiveGraphGenerator();
        var result = generator.generate(new GenerationRequest("avatar-1", TENANT, defaults, axes,
                mindMap, memory, caps, null, GenerationConfig.defaults()));

        assertThat(result.memoriesCreated()).isGreaterThan(0);

        MindMapStoreSnapshot mindMapSnap = mindMap.snapshot(TENANT);
        MemoryStoreSnapshot memorySnap = memory.snapshot(TENANT);
        var capsState = caps.loadState(TENANT, "avatar-1");

        var mindMap2 = new InMemoryMindMapStore();
        var memory2 = new InMemoryMemoryStore(principal);
        var caps2 = new InMemoryCapsEngine();
        mindMap2.restore(mindMapSnap);
        memory2.restore(memorySnap);
        caps2.saveState(capsState);

        assertThat(mindMap2.snapshot(TENANT)).isEqualTo(mindMapSnap);
        assertThat(memory2.snapshot(TENANT)).isEqualTo(memorySnap);
        assertThat(caps2.loadState(TENANT, "avatar-1")).isEqualTo(capsState);
    }
}
